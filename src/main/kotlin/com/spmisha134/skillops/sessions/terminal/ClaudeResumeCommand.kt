package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.ClaudeResumePermissionMode
import com.spmisha134.skillops.sessions.model.ClaudeSessionId

object ClaudeResumeCommand {
    fun build(
        sessionId: String,
        modelName: String? = null,
        permissionMode: ClaudeResumePermissionMode = ClaudeResumePermissionMode.RESTORE_SESSION,
    ): String {
        require(ClaudeSessionId.isValid(sessionId)) { "Invalid Claude session ID." }
        return "${prefix(modelName, permissionMode)} --resume $sessionId"
    }

    fun continueMostRecent(
        permissionMode: ClaudeResumePermissionMode = ClaudeResumePermissionMode.RESTORE_SESSION,
        modelName: String? = null,
    ): String = "${prefix(modelName, permissionMode)} --continue"

    fun chooseSession(
        permissionMode: ClaudeResumePermissionMode = ClaudeResumePermissionMode.RESTORE_SESSION,
        modelName: String? = null,
    ): String = "${prefix(modelName, permissionMode)} --resume"

    fun resumeNamed(
        name: String,
        permissionMode: ClaudeResumePermissionMode = ClaudeResumePermissionMode.RESTORE_SESSION,
        modelName: String? = null,
    ): String = "${prefix(modelName, permissionMode)} --resume ${ShellArguments.quote(name)}"

    fun fork(
        sessionId: String,
        modelName: String? = null,
        permissionMode: ClaudeResumePermissionMode = ClaudeResumePermissionMode.RESTORE_SESSION,
    ): String = "${build(sessionId, modelName, permissionMode)} --fork-session"

    private fun prefix(modelName: String?, permissionMode: ClaudeResumePermissionMode): String =
        "claude${modelName?.let { " --model ${ShellArguments.quote(it)}" }.orEmpty()}" +
            ClaudePermissionArguments.build(permissionMode)
}
