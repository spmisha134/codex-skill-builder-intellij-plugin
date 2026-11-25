package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode
import java.nio.file.Path

object CodexForkCommand {
    fun build(
        sessionId: String,
        targetProjectRoot: Path,
        modelName: String? = null,
        permissionMode: CodexResumePermissionMode = CodexResumePermissionMode.RESTORE_SESSION,
    ): String =
        "codex${CodexPermissionArguments.build(permissionMode)} fork" +
            " --cd ${ShellArguments.quote(targetProjectRoot.toAbsolutePath().normalize().toString())}" +
            "${modelName?.let { " --model ${ShellArguments.quote(it)}" }.orEmpty()} $sessionId"
}
