package com.spmisha134.skillops.agentconfig.model

import java.nio.file.Path

data class ConfigSource(
    val path: Path,
    val scope: ConfigScope,
    val exists: Boolean,
    val readable: Boolean,
    val active: Boolean,
    val summary: String,
)
