package com.spmisha134.skillops.memory.service

import com.spmisha134.skillops.memory.discovery.AgentMemoryDiscoverer
import com.spmisha134.skillops.memory.model.MemoryDiscoveryResult
import com.spmisha134.skillops.memory.provider.claude.ClaudeMemoryDiscoverer
import com.spmisha134.skillops.memory.provider.codex.CodexMemoryDiscoverer
import java.nio.file.Path

class MemoryExplorerService(
    private val discoverers: List<AgentMemoryDiscoverer> = listOf(CodexMemoryDiscoverer(), ClaudeMemoryDiscoverer()),
) {
    fun discover(currentProject: Path?): MemoryDiscoveryResult {
        val results = discoverers.map { discoverer ->
            runCatching { discoverer.discover(currentProject) }.getOrElse {
                MemoryDiscoveryResult(emptyList(), listOf("A memory provider could not be scanned: ${it.message}"))
            }
        }
        return MemoryDiscoveryResult(results.flatMap { it.memories }, results.flatMap { it.warnings }.distinct())
    }
}
