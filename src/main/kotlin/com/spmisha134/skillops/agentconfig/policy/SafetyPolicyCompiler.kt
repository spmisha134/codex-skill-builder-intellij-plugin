package com.spmisha134.skillops.agentconfig.policy

import com.spmisha134.skillops.agentconfig.io.NativeFileFingerprint
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.ConfigScope
import com.spmisha134.skillops.agentconfig.model.EnforcementLevel
import com.spmisha134.skillops.agentconfig.model.SafetyPolicy
import com.spmisha134.skillops.agentconfig.model.SafetyPolicyPlan
import java.nio.file.Path

class SafetyPolicyCompiler(private val userHome: Path = Path.of(System.getProperty("user.home"))) {
    fun supportedScopes(agent: AgentKind, policy: SafetyPolicy, hasProject: Boolean): List<ConfigScope> =
        when {
            policy.needsPath -> if (agent == AgentKind.CLAUDE && hasProject) listOf(ConfigScope.PROJECT) else emptyList()
            agent == AgentKind.GEMINI || !hasProject -> listOf(ConfigScope.USER)
            else -> listOf(ConfigScope.PROJECT, ConfigScope.USER)
        }

    fun compile(
        agent: AgentKind,
        policy: SafetyPolicy,
        projectRoot: Path?,
        projectScope: Boolean,
        values: List<String> = emptyList(),
    ): SafetyPolicyPlan {
        val paths = values.map(String::trim).filter(String::isNotEmpty).distinct()
        if (policy.needsPath) {
            require(paths.isNotEmpty()) { "Choose at least one protected path." }
            require(projectScope) { "File and directory policies are available at current-project scope only." }
            require(projectRoot != null) { "Path protection requires an open project." }
            val canonicalRoot = projectRoot.toRealPath()
            paths.forEach { raw ->
                val candidate = Path.of(raw).let { if (it.isAbsolute) it else canonicalRoot.resolve(it) }.toAbsolutePath().normalize()
                require(candidate.startsWith(canonicalRoot)) { "Protected paths must stay inside the current project." }
                if (java.nio.file.Files.exists(candidate)) {
                    require(candidate.toRealPath().startsWith(canonicalRoot)) { "A protected path resolves outside the current project." }
                } else {
                    var existingParent = candidate.parent
                    while (existingParent != null && !java.nio.file.Files.exists(existingParent)) existingParent = existingParent.parent
                    require(existingParent?.toRealPath()?.startsWith(canonicalRoot) == true) { "Protected paths must stay inside the current project." }
                }
            }
        }
        if (policy.needsCommand) {
            require(paths.size == 1) { "Enter one exact command prefix for a custom restriction." }
            val command = paths.single()
            require(command.length <= 240 && !command.contains(Regex("[;&|><`$\\n\\r*?]"))) {
                "Use one literal command prefix without shell operators, expansions, or wildcards."
            }
        }
        val scope = if (projectScope) ConfigScope.PROJECT else ConfigScope.USER
        val target = when (agent) {
            AgentKind.CODEX -> (if (projectScope) projectRoot?.resolve(".codex/rules/skillops.rules") else userHome.resolve(".codex/rules/skillops.rules"))
            AgentKind.CLAUDE -> if (projectScope) projectRoot?.resolve(".claude/settings.local.json") else (System.getenv("CLAUDE_CONFIG_DIR")?.let(Path::of) ?: userHome.resolve(".claude")).resolve("settings.json")
            AgentKind.GEMINI -> if (projectScope) null else userHome.resolve(".gemini/policies/skillops.toml")
        }
        val supported = target != null && scope in supportedScopes(agent, policy, projectRoot != null)
        val selectedPaths = if (policy.needsPath) paths.map { raw ->
            val path = Path.of(raw).let { if (it.isAbsolute) it else projectRoot!!.resolve(it) }.toAbsolutePath().normalize()
            projectRoot!!.toAbsolutePath().normalize().relativize(path).toString().replace('\\', '/')
        } else emptyList()
        val commandPrefixes = when (policy) {
            SafetyPolicy.NO_GIT_PUSH -> listOf("git push")
            SafetyPolicy.NO_DESTRUCTIVE_GIT -> listOf("git push --force", "git reset --hard", "git clean", "git checkout --", "git restore")
            SafetyPolicy.CUSTOM_RESTRICTION -> paths
            else -> emptyList()
        }
        val entries = if (!supported) emptyList() else compileEntries(agent, policy, paths, commandPrefixes)
        val boundary = when {
            !supported -> when {
                policy.needsPath -> "${agent.displayName} has no safe native mapping for this path restriction at the selected scope."
                projectScope && agent == AgentKind.GEMINI -> "Gemini workspace policy files are disabled; choose user scope."
                else -> "No safe native mapping is available."
            }
            policy.needsPath && agent == AgentKind.CLAUDE -> "Covers Claude’s file tools. Shell commands and MCP tools can still access these paths."
            agent == AgentKind.CODEX -> "Covers matching Codex commands that request execution outside the sandbox."
            agent == AgentKind.GEMINI -> "Covers Gemini’s shell tool in supported policy modes. Administrator rules take precedence."
            else -> "Covers matching calls to Claude’s Bash tool."
        }
        val supportedTarget = target.takeIf { supported }
        return SafetyPolicyPlan(
            agent, policy, supportedTarget, entries,
            if (supported) EnforcementLevel.ENFORCED else EnforcementLevel.UNSUPPORTED,
            scope, boundary, selectedPaths,
            supportedTarget?.let(NativeFileFingerprint::read) ?: NativeFileFingerprint.MISSING,
            requiresNewSession = agent != AgentKind.CLAUDE,
            commandPrefixes = commandPrefixes,
        )
    }

    private fun compileEntries(
        agent: AgentKind,
        policy: SafetyPolicy,
        values: List<String>,
        commandPrefixes: List<String>,
    ): List<String> {
        if (policy.needsPath) {
            return values.flatMap { raw ->
                val directorySuffix = if (policy == SafetyPolicy.PROTECTED_DIRECTORIES) "/**" else ""
                val normalized = raw.replace("\\", "/").replace(":", "\\:")
                val escaped = (if (normalized.startsWith('/')) normalized else "./$normalized") + directorySuffix
                buildList {
                    if (policy == SafetyPolicy.SENSITIVE_FILES) add("Read($escaped)")
                    add("Edit($escaped)")
                    add("Write($escaped)")
                }
            }
        }
        return when (agent) {
            AgentKind.CLAUDE -> commandPrefixes.map { "Bash($it:*)" }
            AgentKind.CODEX -> commandPrefixes.map { prefix -> "prefix_rule(pattern=[${prefix.split(' ').joinToString(", ") { quote(it) }}], decision=\"forbidden\")" }
            AgentKind.GEMINI -> commandPrefixes.map { prefix -> "[[rule]]\ntoolName = \"run_shell_command\"\ncommandPrefix = ${quote(prefix)}\ndecision = \"deny\"\npriority = 900" }
        }
    }

    private fun quote(value: String) = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""
}
