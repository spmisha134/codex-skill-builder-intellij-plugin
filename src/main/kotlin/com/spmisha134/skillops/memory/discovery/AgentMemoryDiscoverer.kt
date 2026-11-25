package com.spmisha134.skillops.memory.discovery

import com.spmisha134.skillops.memory.model.MemoryDiscoveryResult
import java.nio.file.Path

fun interface AgentMemoryDiscoverer {
    fun discover(currentProject: Path?): MemoryDiscoveryResult
}
