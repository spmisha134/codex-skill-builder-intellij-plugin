package com.spmisha134.skillops.agentconfig.model

data class AgentOverview(
    val agent: AgentKind,
    val availability: AgentAvailability,
    val version: String?,
    val executable: String?,
    val sources: List<ConfigSource>,
    val categorySummary: String,
    val protectionSummary: String,
    val warnings: List<String>,
)
