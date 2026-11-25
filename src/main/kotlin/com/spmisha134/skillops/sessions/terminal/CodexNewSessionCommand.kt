package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode

object CodexNewSessionCommand {
    fun build(
        modelName: String? = null,
        permissionMode: CodexResumePermissionMode = CodexResumePermissionMode.RESTORE_SESSION,
    ): String =
        "codex${CodexPermissionArguments.build(permissionMode)}" +
            modelName?.let { " --model ${ShellArguments.quote(it)}" }.orEmpty()
}
