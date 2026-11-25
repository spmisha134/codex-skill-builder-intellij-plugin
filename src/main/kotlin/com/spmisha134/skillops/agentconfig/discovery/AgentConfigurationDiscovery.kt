package com.spmisha134.skillops.agentconfig.discovery

import com.spmisha134.skillops.agentconfig.model.AgentAvailability
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.AgentOverview
import com.spmisha134.skillops.agentconfig.model.ConfigScope
import com.spmisha134.skillops.agentconfig.model.ConfigSource
import java.nio.file.Files
import java.nio.file.Path

class AgentConfigurationDiscovery(
    private val userHome: Path = Path.of(System.getProperty("user.home")),
    private val versionProbe: VersionProbe = VersionProbe(),
) {
    fun discover(projectRoot: Path?): List<AgentOverview> = AgentKind.entries.map { inspect(it, projectRoot) }

    private fun inspect(agent: AgentKind, projectRoot: Path?): AgentOverview {
        val executablePath = versionProbe.locate(agent.command)
        val (version, probeWarning) = executablePath?.let { versionProbe.probe(it.toString()) } ?: (null to null)
        val paths = sourcePaths(agent, projectRoot).distinctBy { it.first.toAbsolutePath().normalize() }
        val sources = paths.map { (path, scope) -> source(path, scope) }
        val existingText = sources.filter { it.exists && it.readable }.mapNotNull { source ->
            runCatching { if (Files.size(source.path) <= 1_048_576) Files.readString(source.path) else null }.getOrNull()
        }
        val categories = buildList {
            if (containsKey(existingText, "mcpServers|mcp_servers")) add("MCP configured")
            if (containsKey(existingText, "hooks|BeforeTool|PreToolUse")) add("hooks configured")
            if (containsKey(existingText, "permissions|prefix_rule|commandPrefix")) add("permissions/policies configured")
            if (sources.any { it.exists && (it.path.fileName.toString().contains("AGENTS") || it.path.fileName.toString().contains("CLAUDE") || it.path.fileName.toString().contains("GEMINI")) }) add("instructions")
        }.joinToString(" · ").ifBlank { "No supported configuration detected" }
        val hasRestrictions = existingText.any { Regex("(?i)(forbidden|\\\"deny\\\"|ask_user)").containsMatchIn(it) }
        return AgentOverview(
            agent = agent,
            availability = when { executablePath == null -> AgentAvailability.NOT_INSTALLED; version != null -> AgentAvailability.AVAILABLE; else -> AgentAvailability.UNAVAILABLE },
            version = version,
            executable = executablePath?.toString(),
            sources = sources,
            categorySummary = categories,
            protectionSummary = if (hasRestrictions) "Native restriction rules detected; scope and overrides need review" else "No recognized restriction rules detected",
            warnings = listOfNotNull(probeWarning, if (existingText.size < sources.count { it.readable }) "Some configuration sources are too large or could not be read." else null),
        )
    }

    private fun sourcePaths(agent: AgentKind, project: Path?): List<Pair<Path, ConfigScope>> = when (agent) {
        AgentKind.CODEX -> listOfNotNull(
            (System.getenv("CODEX_HOME")?.let(Path::of) ?: userHome.resolve(".codex")).resolve("config.toml") to ConfigScope.USER,
            (System.getenv("CODEX_HOME")?.let(Path::of) ?: userHome.resolve(".codex")).resolve("rules/skillops.rules") to ConfigScope.USER,
            project?.resolve(".codex/config.toml")?.let { it to ConfigScope.PROJECT },
            project?.resolve(".codex/rules/skillops.rules")?.let { it to ConfigScope.PROJECT },
            project?.resolve("AGENTS.md")?.let { it to ConfigScope.PROJECT },
        ) + filesIn((System.getenv("CODEX_HOME")?.let(Path::of) ?: userHome.resolve(".codex")).resolve("rules"), ConfigScope.USER) +
            project?.let { filesIn(it.resolve(".codex/rules"), ConfigScope.PROJECT) }.orEmpty()
        AgentKind.CLAUDE -> listOfNotNull(
            (System.getenv("CLAUDE_CONFIG_DIR")?.let(Path::of) ?: userHome.resolve(".claude")).resolve("settings.json") to ConfigScope.USER,
            project?.resolve(".claude/settings.json")?.let { it to ConfigScope.PROJECT },
            project?.resolve(".claude/settings.local.json")?.let { it to ConfigScope.PROJECT },
            project?.resolve("CLAUDE.md")?.let { it to ConfigScope.PROJECT },
            project?.resolve("AGENTS.md")?.let { it to ConfigScope.PROJECT },
        ) + filesIn((System.getenv("CLAUDE_CONFIG_DIR")?.let(Path::of) ?: userHome.resolve(".claude")).resolve("rules"), ConfigScope.USER) +
            project?.let { filesIn(it.resolve(".claude/rules"), ConfigScope.PROJECT) }.orEmpty()
        AgentKind.GEMINI -> listOfNotNull(
            userHome.resolve(".gemini/settings.json") to ConfigScope.USER,
            userHome.resolve(".gemini/policies/skillops.toml") to ConfigScope.USER,
            project?.resolve(".gemini/settings.json")?.let { it to ConfigScope.PROJECT },
            project?.resolve("GEMINI.md")?.let { it to ConfigScope.PROJECT },
        ) + filesIn(userHome.resolve(".gemini/policies"), ConfigScope.USER)
    }

    private fun filesIn(directory: Path, scope: ConfigScope): List<Pair<Path, ConfigScope>> =
        if (!Files.isDirectory(directory) || Files.isSymbolicLink(directory)) emptyList()
        else runCatching { Files.list(directory).use { stream -> stream.filter { Files.isRegularFile(it) && !Files.isSymbolicLink(it) }.map { it to scope }.toList() } }.getOrDefault(emptyList())

    private fun source(path: Path, scope: ConfigScope): ConfigSource {
        val exists = Files.exists(path)
        val readable = exists && Files.isReadable(path) && Files.isRegularFile(path)
        return ConfigSource(path, scope, exists, readable, active = exists, summary = when {
            !exists -> "Not created"
            !readable -> "Unreadable"
            else -> "${runCatching { Files.size(path) }.getOrDefault(0)} bytes"
        })
    }

    private fun containsKey(texts: List<String>, pattern: String): Boolean =
        texts.any { Regex("(?i)(?:\\\"(?:$pattern)\\\"\\s*:|\\b(?:$pattern)\\b)").containsMatchIn(it) }
}
