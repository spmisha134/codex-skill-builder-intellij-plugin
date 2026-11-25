package com.spmisha134.skillops.sessions.terminal

import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Path

class CodexForkCommandTest {
    @Test
    fun `forks a session into the selected project`() {
        assertEquals(
            "codex fork --cd '/work/target project' 019cb301-f5cf-76c0-a1db-8ef3580d7800",
            CodexForkCommand.build(
                "019cb301-f5cf-76c0-a1db-8ef3580d7800",
                Path.of("/work/target project"),
            ),
        )
    }

    @Test
    fun `adds selected model and permission flags`() {
        assertEquals(
            "codex --approve-for-me fork --cd '/work/target' --model 'gpt-6-sol' " +
                "019cb301-f5cf-76c0-a1db-8ef3580d7800",
            CodexForkCommand.build(
                "019cb301-f5cf-76c0-a1db-8ef3580d7800",
                Path.of("/work/target"),
                "gpt-6-sol",
                CodexResumePermissionMode.AUTO_REVIEW,
            ),
        )
    }
}
