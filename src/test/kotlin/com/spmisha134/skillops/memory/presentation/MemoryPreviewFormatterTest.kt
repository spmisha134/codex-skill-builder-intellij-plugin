package com.spmisha134.skillops.memory.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class MemoryPreviewFormatterTest {
    @Test
    fun `shows stored guidance without front matter, paths, or code blocks`() {
        val content = """
            ---
            type: feedback
            ---
            ## Build
            - cwd=/private/project
            - Read [the runbook](runbook.md).
            ```shell
            ./gradlew check
            ```
            - Use `Java 21`.
        """.trimIndent()

        assertEquals(
            "Build\n• Read the runbook.\n\n• Use Java 21.",
            MemoryPreviewFormatter.format(content, ""),
        )
    }

    @Test
    fun `prefers matching guidance beyond the first six excerpts`() {
        val content = (1..8).joinToString("\n") { "- Saved note $it" }
        assertEquals("• Saved note 8", MemoryPreviewFormatter.format(content, "note 8"))
        assertEquals(6, MemoryPreviewFormatter.format(content, "").lineSequence().count { it.startsWith("•") })
    }
}
