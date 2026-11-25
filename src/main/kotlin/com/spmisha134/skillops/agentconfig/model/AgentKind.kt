package com.spmisha134.skillops.agentconfig.model

enum class AgentKind(val displayName: String, val command: String) {
    CODEX("Codex CLI", "codex"),
    CLAUDE("Claude Code", "claude"),
    GEMINI("Gemini CLI", "gemini"),
}
