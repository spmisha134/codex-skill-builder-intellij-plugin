package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.ClaudeResumePermissionMode

internal object ClaudePermissionArguments {
    fun build(mode: ClaudeResumePermissionMode): String = when (mode) {
        ClaudeResumePermissionMode.RESTORE_SESSION -> ""
        ClaudeResumePermissionMode.MANUAL -> " --permission-mode manual"
        ClaudeResumePermissionMode.AUTO_REVIEW -> " --permission-mode auto"
        ClaudeResumePermissionMode.ACCEPT_EDITS -> " --permission-mode acceptEdits"
        ClaudeResumePermissionMode.PLAN -> " --permission-mode plan"
        ClaudeResumePermissionMode.DENY_PROMPTS -> " --permission-mode dontAsk"
        ClaudeResumePermissionMode.BYPASS_PERMISSIONS -> " --dangerously-skip-permissions"
    }
}
