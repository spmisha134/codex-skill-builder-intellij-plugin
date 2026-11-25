package com.spmisha134.skillops.agentconfig.model

import java.nio.file.Path

data class NativeSettingPlan(
    val agent: AgentKind,
    val target: Path,
    val setting: String,
    val value: String,
    val before: String,
    val after: String,
    val fingerprint: String,
    val originalBytes: ByteArray?,
)
