package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode

internal object CodexPermissionArguments {
    fun build(mode: CodexResumePermissionMode): String = when (mode) {
        CodexResumePermissionMode.RESTORE_SESSION -> ""
        CodexResumePermissionMode.ASK_WHEN_NEEDED ->
            " --sandbox workspace-write --ask-for-approval on-request"
        CodexResumePermissionMode.AUTO_REVIEW -> " --approve-for-me"
        CodexResumePermissionMode.READ_ONLY ->
            " --sandbox read-only --ask-for-approval on-request"
        CodexResumePermissionMode.FULL_ACCESS ->
            " --dangerously-bypass-approvals-and-sandbox"
    }
}
