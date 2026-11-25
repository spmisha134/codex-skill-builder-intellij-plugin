package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.ClaudeResumePermissionMode

object ClaudeNewSessionCommand {
    fun build(
        modelName: String? = null,
        permissionMode: ClaudeResumePermissionMode = ClaudeResumePermissionMode.RESTORE_SESSION,
    ): String =
        "claude${modelName?.let { " --model ${ShellArguments.quote(it)}" }.orEmpty()}" +
            ClaudePermissionArguments.build(permissionMode)
}
