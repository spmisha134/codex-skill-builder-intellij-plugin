package com.spmisha134.skillops.memory.provider.codex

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
import java.security.MessageDigest
import java.time.Instant

class CodexMemoryDiscoverer(
    private val codexHome: Path = System.getenv("CODEX_HOME")?.let(Path::of)
        ?: Path.of(System.getProperty("user.home"), ".codex"),
    private val reader: MemorySourceReader = MemorySourceReader(),
) : AgentMemoryDiscoverer {
    override fun discover(currentProject: Path?): MemoryDiscoveryResult {
        val warnings = mutableListOf<String>()
        val discovered = mutableListOf<AgentMemory>()
        var foundStore = false
        listOf("memories" to "v1", "memories_v2" to "v2").forEach { (directory, version) ->
            val root = codexHome.resolve(directory)
            if (!Files.isDirectory(root)) return@forEach
            foundStore = true
            Files.walk(root, 4).use { paths ->
                paths.filter { it.fileName.toString() in RECOGNIZED_FILES }.forEach { source ->
                    try {
                        val content = reader.read(source, root)
                        val attrs = Files.readAttributes(source, BasicFileAttributes::class.java)
                        val canonicalProject = currentProject?.let { runCatching { it.toRealPath() }.getOrNull() }
                        val associated = canonicalProject?.takeIf { content.contains(it.toString()) }
                        discovered += AgentMemory(
                            id = "codex:$version:${source.toAbsolutePath().normalize()}",
                            provider = MemoryProvider.CODEX,
                            name = if (source.fileName.toString() == "MEMORY.md") "Memory" else "Memory summary",
                            kind = if (source.fileName.toString() == "MEMORY.md") "Memory document" else "Provider summary",
                            scope = MemoryScope.GLOBAL,
                            projectName = associated?.fileName?.toString(),
                            projectPath = associated,
                            association = if (associated != null) AssociationConfidence.INFERRED else AssociationConfidence.UNKNOWN,
                            source = source,
                            lastModified = Instant.ofEpochMilli(attrs.lastModifiedTime().toMillis()),
                            providerModified = null,
                            storageVersion = version,
                            originalContent = content,
                        )
                    } catch (error: Exception) {
                        warnings += "Could not read Codex memory ${source.fileName}: ${error.message}"
                    }
                }
            }
        }
        if (!foundStore) warnings += "Codex memory storage has not been created under the effective Codex home."
        val unique = discovered.groupBy { digest(it.originalContent) }.values.map { equivalent ->
            val preferred = equivalent.maxByOrNull { if (it.storageVersion == "v2") 2 else 1 }!!
            val versions = equivalent.mapNotNull { it.storageVersion }.distinct()
            if (versions.size > 1) preferred.copy(storageVersion = "${versions.joinToString(" + ")} (identical content)") else preferred
        }.sortedBy { it.name.lowercase() }
        return MemoryDiscoveryResult(unique, warnings.distinct())
    }

    private fun digest(content: String): String = MessageDigest.getInstance("SHA-256")
        .digest(content.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        private val RECOGNIZED_FILES = setOf("MEMORY.md", "memory_summary.md")
    }
}
