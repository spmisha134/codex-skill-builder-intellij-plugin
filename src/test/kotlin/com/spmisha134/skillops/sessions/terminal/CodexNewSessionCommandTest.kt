package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode
import org.junit.Assert.assertEquals
import org.junit.Test

class CodexNewSessionCommandTest {
    @Test
    fun `builds new Codex session commands`() {
        assertEquals("codex", CodexNewSessionCommand.build())
        assertEquals(
            "codex --approve-for-me --model 'gpt-6-sol'",
            CodexNewSessionCommand.build("gpt-6-sol", CodexResumePermissionMode.AUTO_REVIEW),
        )
        assertEquals(
            "codex --sandbox read-only --ask-for-approval on-request",
            CodexNewSessionCommand.build(permissionMode = CodexResumePermissionMode.READ_ONLY),
        )
    }
}
