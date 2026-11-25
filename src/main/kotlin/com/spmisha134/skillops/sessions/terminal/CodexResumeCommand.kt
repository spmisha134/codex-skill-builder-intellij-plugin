package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode

object CodexResumeCommand {
    fun build(
        sessionId: String,
        modelName: String? = null,
        permissionMode: CodexResumePermissionMode = CodexResumePermissionMode.RESTORE_SESSION,
    ): String =
        "codex${CodexPermissionArguments.build(permissionMode)} resume" +
            "${modelName?.let { " --model ${ShellArguments.quote(it)}" }.orEmpty()} $sessionId"
}
