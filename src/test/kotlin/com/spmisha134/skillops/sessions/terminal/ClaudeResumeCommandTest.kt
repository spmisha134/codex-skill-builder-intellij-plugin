package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.ClaudeResumePermissionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ClaudeResumeCommandTest {
    private val sessionId = "11111111-1111-4111-8111-111111111111"

    @Test
    fun `rejects malformed IDs at the terminal boundary`() {
        for (invalid in listOf("", "1-1-1-1-1", "$sessionId extra", "$sessionId\n", "$sessionId!")) {
            assertThrows(IllegalArgumentException::class.java) { ClaudeResumeCommand.build(invalid) }
            assertThrows(IllegalArgumentException::class.java) { ClaudeResumeCommand.fork(invalid) }
        }
    }

    @Test
    fun `builds Claude resume command variants`() {
        assertEquals("claude --resume $sessionId", ClaudeResumeCommand.build(sessionId))
        assertEquals("claude --continue", ClaudeResumeCommand.continueMostRecent())
        assertEquals("claude --resume", ClaudeResumeCommand.chooseSession())
        assertEquals("claude --resume 'my session'", ClaudeResumeCommand.resumeNamed("my session"))
        assertEquals("claude --resume 'Bob'\\''s session'", ClaudeResumeCommand.resumeNamed("Bob's session"))
    }

    @Test
    fun `adds recorded model when available`() {
        assertEquals(
            "claude --model 'claude-sonnet-5' --resume $sessionId",
            ClaudeResumeCommand.build(sessionId, "claude-sonnet-5"),
        )
    }

    @Test
    fun `passes the selected model to Claude resume shortcuts`() {
        assertEquals("claude --model 'opus' --continue", ClaudeResumeCommand.continueMostRecent(modelName = "opus"))
        assertEquals("claude --model 'opus' --resume", ClaudeResumeCommand.chooseSession(modelName = "opus"))
        assertEquals("claude --model 'opus' --resume 'my session'", ClaudeResumeCommand.resumeNamed("my session", modelName = "opus"))
    }

    @Test
    fun `forks a Claude session with a new session id`() {
        assertEquals(
            "claude --model 'claude-sonnet-5' --permission-mode auto --resume $sessionId --fork-session",
            ClaudeResumeCommand.fork(
                sessionId,
                "claude-sonnet-5",
                ClaudeResumePermissionMode.AUTO_REVIEW,
            ),
        )
    }

    @Test
    fun `adds selected Claude permission mode to every resume variant`() {
        assertEquals(
            "claude --permission-mode auto --resume $sessionId",
            ClaudeResumeCommand.build(
                sessionId,
                permissionMode = ClaudeResumePermissionMode.AUTO_REVIEW,
            ),
        )
        assertEquals(
            "claude --permission-mode acceptEdits --continue",
            ClaudeResumeCommand.continueMostRecent(ClaudeResumePermissionMode.ACCEPT_EDITS),
        )
        assertEquals(
            "claude --permission-mode plan --resume",
            ClaudeResumeCommand.chooseSession(ClaudeResumePermissionMode.PLAN),
        )
        assertEquals(
            "claude --permission-mode dontAsk --resume 'my session'",
            ClaudeResumeCommand.resumeNamed("my session", ClaudeResumePermissionMode.DENY_PROMPTS),
        )
        assertEquals(
            "claude --dangerously-skip-permissions --resume $sessionId",
            ClaudeResumeCommand.build(
                sessionId,
                permissionMode = ClaudeResumePermissionMode.BYPASS_PERMISSIONS,
            ),
        )
    }
}
