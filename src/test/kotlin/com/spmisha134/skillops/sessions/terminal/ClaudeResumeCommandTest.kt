package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.ClaudeResumePermissionMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ClaudeResumeCommandTest {
    @Test
    fun `builds Claude resume command variants`() {
        assertEquals("claude --resume session-123", ClaudeResumeCommand.build("session-123"))
        assertEquals("claude --continue", ClaudeResumeCommand.continueMostRecent())
        assertEquals("claude --resume", ClaudeResumeCommand.chooseSession())
        assertEquals("claude --resume 'my session'", ClaudeResumeCommand.resumeNamed("my session"))
        assertEquals("claude --resume 'Bob'\\''s session'", ClaudeResumeCommand.resumeNamed("Bob's session"))
    }

    @Test
    fun `adds recorded model when available`() {
        assertEquals(
            "claude --model 'claude-sonnet-5' --resume session-123",
            ClaudeResumeCommand.build("session-123", "claude-sonnet-5"),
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
            "claude --model 'claude-sonnet-5' --permission-mode auto --resume session-123 --fork-session",
            ClaudeResumeCommand.fork(
                "session-123",
                "claude-sonnet-5",
                ClaudeResumePermissionMode.AUTO_REVIEW,
            ),
        )
    }

    @Test
    fun `adds selected Claude permission mode to every resume variant`() {
        assertEquals(
            "claude --permission-mode auto --resume session-123",
            ClaudeResumeCommand.build(
                "session-123",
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
            "claude --dangerously-skip-permissions --resume session-123",
            ClaudeResumeCommand.build(
                "session-123",
                permissionMode = ClaudeResumePermissionMode.BYPASS_PERMISSIONS,
            ),
        )
    }
}
