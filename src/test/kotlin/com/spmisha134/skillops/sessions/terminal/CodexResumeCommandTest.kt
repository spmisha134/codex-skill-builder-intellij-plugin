package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode
import org.junit.Assert.assertEquals
import org.junit.Test

class CodexResumeCommandTest {
    @Test
    fun `builds explicit codex resume command`() {
        assertEquals(
            "codex resume 019cb301-f5cf-76c0-a1db-8ef3580d7800",
            CodexResumeCommand.build("019cb301-f5cf-76c0-a1db-8ef3580d7800"),
        )
    }

    @Test
    fun `adds recorded model when available`() {
        assertEquals(
            "codex resume --model 'gpt-6-codex' 019cb301-f5cf-76c0-a1db-8ef3580d7800",
            CodexResumeCommand.build("019cb301-f5cf-76c0-a1db-8ef3580d7800", "gpt-6-codex"),
        )
    }

    @Test
    fun `adds selected Codex permission flags before resume`() {
        val sessionId = "019cb301-f5cf-76c0-a1db-8ef3580d7800"

        assertEquals(
            "codex --sandbox workspace-write --ask-for-approval on-request resume $sessionId",
            CodexResumeCommand.build(
                sessionId,
                permissionMode = CodexResumePermissionMode.ASK_WHEN_NEEDED,
            ),
        )
        assertEquals(
            "codex --approve-for-me resume --model 'gpt-6-sol' $sessionId",
            CodexResumeCommand.build(
                sessionId,
                "gpt-6-sol",
                CodexResumePermissionMode.AUTO_REVIEW,
            ),
        )
        assertEquals(
            "codex --sandbox read-only --ask-for-approval on-request resume $sessionId",
            CodexResumeCommand.build(
                sessionId,
                permissionMode = CodexResumePermissionMode.READ_ONLY,
            ),
        )
        assertEquals(
            "codex --dangerously-bypass-approvals-and-sandbox resume $sessionId",
            CodexResumeCommand.build(
                sessionId,
                permissionMode = CodexResumePermissionMode.FULL_ACCESS,
            ),
        )
    }
}
