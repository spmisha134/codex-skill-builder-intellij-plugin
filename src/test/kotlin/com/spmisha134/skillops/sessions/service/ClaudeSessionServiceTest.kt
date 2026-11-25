package com.spmisha134.skillops.sessions.service

import com.spmisha134.skillops.insights.settings.SkillOpsInsightsSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files

class ClaudeSessionServiceTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `returns only resumable sessions for current project`() {
        val project = temporaryFolder.newFolder("project").toPath()
        Files.createDirectories(project.resolve(".claude/skills/reviewer"))
        val other = temporaryFolder.newFolder("other").toPath()
        val claudeHome = temporaryFolder.newFolder("claude").toPath()
        val sessions = Files.createDirectories(claudeHome.resolve("projects/key"))
        Files.writeString(sessions.resolve("session-123.jsonl"), """
            {"type":"user","sessionId":"session-123","cwd":"$project","message":{"content":"Review this repository using .claude/skills/reviewer"}}
            {"type":"assistant","sessionId":"session-123","cwd":"$project","attributionSkill":"reviewer","message":{"content":"done"}}
        """.trimIndent())
        Files.writeString(sessions.resolve("other-session.jsonl"), """
            {"type":"user","sessionId":"other-session","cwd":"$other","message":{"content":"Other work"}}
        """.trimIndent())

        val result = ClaudeSessionService().findProjectSessions(
            project,
            SkillOpsInsightsSettings(claudeHomePath = claudeHome.toString()),
        )

        assertEquals(1, result.sessions.size)
        assertEquals("session-123", result.sessions.single().resumeTarget.sessionId)
        assertTrue(result.sessions.single().skillNames.any { it.equals("reviewer", ignoreCase = true) })
        assertTrue(result.warnings.any { it.contains("Ignored 1 Claude session") })
    }

    @Test
    fun `empty transcripts cannot appear as fork sources or consume the scan limit`() {
        val project = temporaryFolder.newFolder("target").toPath()
        val claudeHome = temporaryFolder.newFolder("empty-transcript-claude").toPath()
        val sessions = Files.createDirectories(claudeHome.resolve("projects/key"))
        val valid = sessions.resolve("valid-session.jsonl")
        Files.writeString(valid, """
            {"type":"user","sessionId":"valid-session","cwd":"$project","message":{"content":"Existing conversation"}}
        """.trimIndent())
        Files.setLastModifiedTime(valid, java.nio.file.attribute.FileTime.fromMillis(1))
        Files.createFile(sessions.resolve("empty-session.jsonl"))

        val result = ClaudeSessionService().findForkableSessions(
            project,
            SkillOpsInsightsSettings(claudeHomePath = claudeHome.toString(), maxSessionsToScan = 1),
        )

        assertEquals(listOf("valid-session"), result.sessions.map { it.resumeTarget.sessionId })
    }

    @Test
    fun `returns sessions from every project when finding fork sources`() {
        val targetProject = temporaryFolder.newFolder("target").toPath()
        val sourceProject = temporaryFolder.newFolder("source").toPath()
        val claudeHome = temporaryFolder.newFolder("fork-claude").toPath()
        val sessions = Files.createDirectories(claudeHome.resolve("projects/key"))
        Files.writeString(sessions.resolve("source-session.jsonl"), """
            {"type":"user","sessionId":"source-session","cwd":"$sourceProject","message":{"content":"Move this work"}}
        """.trimIndent())
        Files.writeString(sessions.resolve("target-session.jsonl"), """
            {"type":"user","sessionId":"target-session","cwd":"$targetProject","message":{"content":"Current work"}}
        """.trimIndent())

        val result = ClaudeSessionService().findForkableSessions(
            targetProject,
            SkillOpsInsightsSettings(claudeHomePath = claudeHome.toString()),
        )

        assertEquals(2, result.sessions.size)
        assertTrue(result.sessions.any { it.resumeTarget.workingDirectory == sourceProject })
        assertTrue(result.warnings.none { it.contains("belonging to other projects") })
    }
}
