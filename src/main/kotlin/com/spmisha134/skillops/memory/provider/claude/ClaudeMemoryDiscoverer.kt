package com.spmisha134.skillops.memory.provider.claude

import com.google.gson.JsonParser
import com.spmisha134.skillops.memory.discovery.AgentMemoryDiscoverer
import com.spmisha134.skillops.memory.discovery.MemorySourceReader
import com.spmisha134.skillops.memory.model.AgentMemory
import com.spmisha134.skillops.memory.model.AssociationConfidence
import com.spmisha134.skillops.memory.model.MemoryDiscoveryResult
import com.spmisha134.skillops.memory.model.MemoryProvider
import com.spmisha134.skillops.memory.model.MemoryScope
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.time.Instant

class ClaudeMemoryDiscoverer(
    private val claudeHome: Path = System.getenv("CLAUDE_CONFIG_DIR")?.let(Path::of)
        ?: Path.of(System.getProperty("user.home"), ".claude"),
    private val reader: MemorySourceReader = MemorySourceReader(),
) : AgentMemoryDiscoverer {
    override fun discover(currentProject: Path?): MemoryDiscoveryResult {
        val projectsRoot = claudeHome.resolve("projects")
        val memories = mutableListOf<AgentMemory>()
        val warnings = mutableListOf<String>()
        if (!Files.isDirectory(projectsRoot)) warnings += "Claude project memory storage has not been created under the configured Claude home."
        if (Files.isDirectory(projectsRoot) && !Files.isSymbolicLink(projectsRoot)) {
            Files.list(projectsRoot).use { projectDirectories ->
                projectDirectories.filter { Files.isDirectory(it) && !Files.isSymbolicLink(it) }.forEach { projectDirectory ->
                    val memoryRoot = projectDirectory.resolve("memory")
                    if (!Files.isDirectory(memoryRoot) || Files.isSymbolicLink(memoryRoot)) return@forEach
                    readMemoryFiles(memoryRoot, projectDirectory.fileName.toString(), currentProject, memories, warnings)
                }
            }
        }
        configuredMemoryRoots(currentProject, warnings).forEach { root ->
            if (Files.isDirectory(root)) readMemoryFiles(root, null, currentProject, memories, warnings, custom = true)
        }
        return MemoryDiscoveryResult(memories.distinctBy { it.id }.sortedBy { it.name.lowercase() }, warnings.distinct())
    }

    private fun readMemoryFiles(
        memoryRoot: Path,
        projectLabel: String?,
        currentProject: Path?,
        memories: MutableList<AgentMemory>,
        warnings: MutableList<String>,
        custom: Boolean = false,
    ) {
        Files.list(memoryRoot).use { sources ->
            sources.filter { it.fileName.toString().endsWith(".md", ignoreCase = true) }.forEach { source ->
                try {
                    val content = reader.read(source, memoryRoot)
                    val metadata = frontMatter(content)
                    val attrs = Files.readAttributes(source, BasicFileAttributes::class.java)
                    val current = !custom && currentProject?.let { currentPath ->
                        val currentKey = encodedRepositoryName(currentPath) ?: encodedProjectName(currentPath)
                        currentKey == projectLabel || encodedProjectName(currentPath) == projectLabel
                    } == true
                    memories += AgentMemory(
                        id = "claude:${source.toAbsolutePath().normalize()}",
                        provider = MemoryProvider.CLAUDE,
                        name = heading(content) ?: source.fileName.toString().removeSuffix(".md"),
                        kind = if (source.fileName.toString() == "MEMORY.md") "Memory index" else metadata["type"] ?: "Topic memory",
                        scope = when { custom -> MemoryScope.UNKNOWN; else -> MemoryScope.PROJECT },
                        projectName = if (custom) null else if (current) currentProject?.fileName?.toString() else projectLabel,
                        projectPath = currentProject?.takeIf { current },
                        association = if (current) AssociationConfidence.INFERRED else AssociationConfidence.UNKNOWN,
                        source = source,
                        lastModified = Instant.ofEpochMilli(attrs.lastModifiedTime().toMillis()),
                        providerModified = metadata["modified"],
                        storageVersion = if (custom) "Configured custom memory directory" else null,
                        originalContent = content,
                    )
                } catch (error: Exception) {
                    warnings += "Could not read Claude memory ${source.fileName}: ${error.message}"
                }
            }
        }
    }

    private fun configuredMemoryRoots(project: Path?, warnings: MutableList<String>): List<Path> {
        val settingsPaths = buildList {
            add(claudeHome.resolve("settings.json"))
            project?.let { add(it.resolve(".claude/settings.json")); add(it.resolve(".claude/settings.local.json")) }
        }
        return settingsPaths.mapNotNull { settingsPath ->
            if (!Files.isRegularFile(settingsPath)) return@mapNotNull null
            runCatching {
                val value = JsonParser.parseString(Files.readString(settingsPath)).asJsonObject
                    .get("autoMemoryDirectory")?.takeIf { it.isJsonPrimitive }?.asString ?: return@runCatching null
                val resolved = when {
                    value.startsWith("~/") -> Path.of(System.getProperty("user.home")).resolve(value.removePrefix("~/"))
                    Path.of(value).isAbsolute -> Path.of(value)
                    else -> return@runCatching null
                }.normalize()
                require(!Files.isSymbolicLink(resolved)) { "Custom memory directory is a symbolic link." }
                val canonical = resolved.toRealPath()
                if (Files.isDirectory(canonical)) canonical else null
            }.onFailure { warnings += "Could not resolve Claude custom memory directory from ${settingsPath.fileName}." }.getOrNull()
        }.distinct()
    }

    private fun frontMatter(content: String): Map<String, String> {
        if (!content.startsWith("---")) return emptyMap()
        val end = content.indexOf("\n---", 3)
        if (end < 0) return emptyMap()
        return content.substring(3, end).lineSequence().mapNotNull { line ->
            val separator = line.indexOf(':')
            if (separator <= 0) null else line.substring(0, separator).trim() to line.substring(separator + 1).trim().trim('"', '\'')
        }.toMap()
    }

    private fun heading(content: String): String? = content.lineSequence()
        .firstOrNull { it.startsWith("# ") }?.removePrefix("# ")?.trim()?.takeIf(String::isNotEmpty)

    private fun encodedProjectName(path: Path): String = path.toAbsolutePath().normalize().toString()
        .replace(Regex("[^A-Za-z0-9_-]"), "-")

    private fun encodedRepositoryName(path: Path): String? {
        var cursor: Path? = path.toAbsolutePath().normalize()
        while (cursor != null) {
            val gitEntry = cursor.resolve(".git")
            if (Files.isDirectory(gitEntry)) return encode(cursor.toRealPath())
            if (Files.isRegularFile(gitEntry)) {
                val reference = Files.readString(gitEntry).lineSequence().firstOrNull()?.removePrefix("gitdir:")?.trim()
                    ?: return encode(cursor.toRealPath())
                val worktreeGitDir = Path.of(reference).let { if (it.isAbsolute) it else cursor.resolve(it) }.normalize()
                val commonDirFile = worktreeGitDir.resolve("commondir")
                val commonDir = if (Files.isRegularFile(commonDirFile)) {
                    val commonReference = Files.readString(commonDirFile).trim()
                    Path.of(commonReference).let { if (it.isAbsolute) it else worktreeGitDir.resolve(it) }.normalize()
                } else worktreeGitDir
                return encode(commonDir.toRealPath().parent)
            }
            cursor = cursor.parent
        }
        return runCatching { encode(path.toRealPath()) }.getOrNull()
    }

    private fun encode(path: Path): String = path.toString().replace(Regex("[^A-Za-z0-9_-]"), "-")
}
