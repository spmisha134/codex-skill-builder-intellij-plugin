package com.spmisha134.skillops.memory.model

data class MemoryDiscoveryResult(
    val memories: List<AgentMemory>,
    val warnings: List<String> = emptyList(),
)
