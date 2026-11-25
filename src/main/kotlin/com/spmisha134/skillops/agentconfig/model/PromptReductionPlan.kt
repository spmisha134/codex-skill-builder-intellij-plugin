package com.spmisha134.skillops.agentconfig.model

import java.nio.file.Path

data class PromptReductionPlan(
    val agent: AgentKind,
    val command: String,
    val target: Path?,
    val nativeEntry: String?,
    val enforcement: EnforcementLevel,
    val limitation: String,
    val requiresNewSession: Boolean,
    val targetFingerprint: String = "<missing>",
)
