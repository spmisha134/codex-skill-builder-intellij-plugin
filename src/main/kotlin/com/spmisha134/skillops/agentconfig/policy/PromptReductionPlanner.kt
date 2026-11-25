package com.spmisha134.skillops.agentconfig.policy

import com.spmisha134.skillops.agentconfig.io.NativeFileFingerprint
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.EnforcementLevel
import com.spmisha134.skillops.agentconfig.model.PromptReductionPlan
import java.nio.file.Path

class PromptReductionPlanner(private val userHome: Path = Path.of(System.getProperty("user.home"))) {
    fun plan(agent: AgentKind, command: String, projectRoot: Path?, projectScope: Boolean): PromptReductionPlan {
        val normalized = validate(command)
        val target = when (agent) {
            AgentKind.CODEX -> if (projectScope) projectRoot?.resolve(".codex/rules/skillops.rules") else userHome.resolve(".codex/rules/skillops.rules")
            AgentKind.CLAUDE -> if (projectScope) projectRoot?.resolve(".claude/settings.local.json") else userHome.resolve(".claude/settings.json")
            AgentKind.GEMINI -> if (projectScope) null else userHome.resolve(".gemini/policies/skillops.toml")
        }
        if (target == null) return PromptReductionPlan(
            agent, normalized, null, null, EnforcementLevel.UNSUPPORTED,
            when (agent) {
                AgentKind.GEMINI -> "Gemini workspace policy files are currently disabled; choose user scope."
                else -> "No open project path is available; choose user scope or open a project."
            }, true,
        )
        val entry = when (agent) {
            AgentKind.CODEX -> "prefix_rule(pattern=[${tokens(normalized).joinToString(", ") { quote(it) }}], decision=\"allow\")"
            AgentKind.CLAUDE -> "Bash(${normalized}:*)"
            AgentKind.GEMINI -> "[[rule]]\ntoolName = \"run_shell_command\"\ncommandPrefix = ${quote(normalized)}\ndecision = \"allow\"\npriority = 100"
        }
        val limitation = when (agent) {
            AgentKind.CODEX -> "Allows this token prefix when Codex requests execution outside its sandbox. Stricter rules still win, and Codex must restart to load rule files."
            AgentKind.CLAUDE -> "Allows this Bash command prefix. Ask/deny rules, wrappers, or different command forms can still prompt or block; settings reload automatically."
            AgentKind.GEMINI -> "Allows this shell-command prefix in supported modes. Higher-priority admin policy and different tool calls can still ask or block."
        }
        return PromptReductionPlan(agent, normalized, target, entry, EnforcementLevel.ENFORCED, limitation, agent != AgentKind.CLAUDE, NativeFileFingerprint.read(target))
    }

    private fun validate(command: String): String {
        val value = command.trim().replace(Regex("\\s+"), " ")
        require(value.isNotEmpty()) { "Enter the exact routine command." }
        require(value.length <= 240) { "The command is too long for a narrow rule." }
        require(value.none { it == ';' || it == '&' || it == '|' || it == '>' || it == '<' || it == '`' || it == '$' || it == '\n' || it == '\r' || it == '*' || it == '?' || it == '\'' || it == '"' || it == '\\' }) {
            "Shell operators, quoting, and expansions are not supported; review one literal command at a time."
        }
        require(!value.contains('*') && !value.contains('?')) { "Wildcards are too broad for prompt reduction." }
        val lower = value.lowercase()
        require(DANGEROUS.none { lower == it || lower.startsWith("$it ") }) { "This operation is consequential and must remain blocked or approval-gated." }
        require(isCuratedRoutineCommand(lower)) {
            "Only recognized read-only Git commands and common project test, lint, check, and build commands can be approved here."
        }
        return value
    }

    private fun isCuratedRoutineCommand(command: String): Boolean {
        val tokens = command.split(' ')
        if (tokens.firstOrNull() == "git") return tokens.getOrNull(1) in setOf("status", "diff", "log", "show")
        val executable = tokens.firstOrNull() ?: return false
        val rest = tokens.drop(1)
        return when (executable) {
            "./gradlew", "gradlew", "mvn", "mvnw", "./mvnw", "cargo", "go", "pytest", "ruff", "npm", "pnpm", "yarn", "bun", "make" -> {
                val operation = rest.firstOrNull()
                val nestedOperation = if (operation == "run") rest.getOrNull(1) else operation
                nestedOperation in setOf("test", "tests", "lint", "check", "build", "verify", "compile", "typecheck", "format-check")
            }
            else -> false
        }
    }

    private fun tokens(command: String): List<String> = command.split(' ').filter(String::isNotBlank)
    private fun quote(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

    companion object {
        private val DANGEROUS = listOf("git push", "git reset", "git clean", "git rebase", "git branch -d", "git branch -D", "rm", "sudo", "curl", "wget", "nc", "ssh", "scp")
    }
}
