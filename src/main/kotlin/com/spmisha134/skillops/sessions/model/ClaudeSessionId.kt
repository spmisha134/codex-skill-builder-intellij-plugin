package com.spmisha134.skillops.sessions.model

internal object ClaudeSessionId {
    private val uuid = Regex("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", RegexOption.IGNORE_CASE)

    fun isValid(value: String): Boolean = uuid.matches(value)
}
