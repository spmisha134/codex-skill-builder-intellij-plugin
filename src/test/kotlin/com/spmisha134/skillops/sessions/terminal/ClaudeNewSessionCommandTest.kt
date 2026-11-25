package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.ClaudeResumePermissionMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ClaudeNewSessionCommandTest {
    @Test
    fun `builds new Claude session commands`() {
        assertEquals("claude", ClaudeNewSessionCommand.build())
        assertEquals(
            "claude --model 'sonnet' --permission-mode auto",
            ClaudeNewSessionCommand.build("sonnet", ClaudeResumePermissionMode.AUTO_REVIEW),
        )
        assertEquals(
            "claude --permission-mode plan",
            ClaudeNewSessionCommand.build(permissionMode = ClaudeResumePermissionMode.PLAN),
        )
    }
}
