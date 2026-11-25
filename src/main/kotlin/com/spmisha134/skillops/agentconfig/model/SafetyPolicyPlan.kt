package com.spmisha134.skillops.agentconfig.model

import java.nio.file.Path

data class SafetyPolicyPlan(
    val agent: AgentKind,
    val policy: SafetyPolicy,
    val target: Path?,
    val nativeEntries: List<String>,
    val enforcement: EnforcementLevel,
    val scope: ConfigScope,
    val boundary: String,
    val paths: List<String> = emptyList(),
    val targetFingerprint: String = "<missing>",
    val requiresNewSession: Boolean = true,
    val commandPrefixes: List<String> = emptyList(),
)
