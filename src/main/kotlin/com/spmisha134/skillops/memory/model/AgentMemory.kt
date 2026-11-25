package com.spmisha134.skillops.memory.model

import java.nio.file.Path
import java.time.Instant

data class AgentMemory(
    val id: String,
    val provider: MemoryProvider,
    val name: String,
    val kind: String,
    val scope: MemoryScope,
    val projectName: String?,
    val projectPath: Path?,
    val association: AssociationConfidence,
    val source: Path,
    val lastModified: Instant?,
    val providerModified: String?,
    val storageVersion: String?,
    val originalContent: String,
)
