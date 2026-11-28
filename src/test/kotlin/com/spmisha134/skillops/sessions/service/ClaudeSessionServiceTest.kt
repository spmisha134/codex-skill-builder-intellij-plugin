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
        Files.writeString(sessions.resolve("11111111-1111-4111-8111-111111111111.jsonl"), """
            {"type":"user","sessionId":"11111111-1111-4111-8111-111111111111","cwd":"$project","message":{"content":"Review this repository using .claude/skills/reviewer"}}
            {"type":"assistant","sessionId":"11111111-1111-4111-8111-111111111111","cwd":"$project","attributionSkill":"reviewer","message":{"content":"done"}}
        """.trimIndent())
        Files.writeString(sessions.resolve("22222222-2222-4222-8222-222222222222.jsonl"), """
            {"type":"user","sessionId":"22222222-2222-4222-8222-222222222222","cwd":"$other","message":{"content":"Other work"}}
        """.trimIndent())

        val result = ClaudeSessionService().findProjectSessions(
            project,
            SkillOpsInsightsSettings(claudeHomePath = claudeHome.toString()),
        )

        assertEquals(1, result.sessions.size)
        assertEquals("11111111-1111-4111-8111-111111111111", result.sessions.single().resumeTarget.sessionId)
        assertTrue(result.sessions.single().skillNames.any { it.equals("reviewer", ignoreCase = true) })
        assertTrue(result.warnings.any { it.contains("Ignored 1 Claude session") })
    }

    @Test
    fun `empty transcripts cannot appear as fork sources or consume the scan limit`() {
        val project = temporaryFolder.newFolder("target").toPath()
        val claudeHome = temporaryFolder.newFolder("empty-transcript-claude").toPath()
        val sessions = Files.createDirectories(claudeHome.resolve("projects/key"))
        val valid = sessions.resolve("33333333-3333-4333-8333-333333333333.jsonl")
        Files.writeString(valid, """
            {"type":"user","sessionId":"33333333-3333-4333-8333-333333333333","cwd":"$project","message":{"content":"Existing conversation"}}
        """.trimIndent())
        Files.setLastModifiedTime(valid, java.nio.file.attribute.FileTime.fromMillis(1))
        Files.createFile(sessions.resolve("empty-session.jsonl"))

        val result = ClaudeSessionService().findForkableSessions(
            project,
            SkillOpsInsightsSettings(claudeHomePath = claudeHome.toString(), maxSessionsToScan = 1),
        )

        assertEquals(listOf("33333333-3333-4333-8333-333333333333"), result.sessions.map { it.resumeTarget.sessionId })
    }

    @Test
    fun `returns sessions from every project when finding fork sources`() {
        val targetProject = temporaryFolder.newFolder("target").toPath()
        val sourceProject = temporaryFolder.newFolder("source").toPath()
        val claudeHome = temporaryFolder.newFolder("fork-claude").toPath()
        val sessions = Files.createDirectories(claudeHome.resolve("projects/key"))
        Files.writeString(sessions.resolve("44444444-4444-4444-8444-444444444444.jsonl"), """
            {"type":"user","sessionId":"44444444-4444-4444-8444-444444444444","cwd":"$sourceProject","message":{"content":"Move this work"}}
        """.trimIndent())
        Files.writeString(sessions.resolve("55555555-5555-4555-8555-555555555555.jsonl"), """
            {"type":"user","sessionId":"55555555-5555-4555-8555-555555555555","cwd":"$targetProject","message":{"content":"Current work"}}
        """.trimIndent())

        val result = ClaudeSessionService().findForkableSessions(
            targetProject,
            SkillOpsInsightsSettings(claudeHomePath = claudeHome.toString()),
        )

        assertEquals(2, result.sessions.size)
        assertTrue(result.sessions.any { it.resumeTarget.workingDirectory == sourceProject })
        assertTrue(result.warnings.none { it.contains("belonging to other projects") })
    }

    @Test
    fun `suggests launch targets only when a transcript ID or filename is a UUID`() {
        val project = temporaryFolder.newFolder("release-project").toPath()
        val claudeHome = temporaryFolder.newFolder("invalid-ids-claude").toPath()
        val sessions = Files.createDirectories(claudeHome.resolve("projects/key"))
        val filenameId = "11111111-1111-4111-8111-11111111111A"
        val transcript = """{"type":"user","sessionId":"invalid session ID","cwd":"$project","message":{"content":"Recorded session"}}"""
        Files.writeString(sessions.resolve("invalid-id.jsonl"), transcript)
        Files.writeString(sessions.resolve("$filenameId.jsonl"), transcript)

        val settings = SkillOpsInsightsSettings(claudeHomePath = claudeHome.toString())
        val service = ClaudeSessionService()

        assertEquals(listOf(filenameId), service.findProjectSessions(project, settings).sessions.map { it.resumeTarget.sessionId })
        assertEquals(listOf(filenameId), service.findForkableSessions(project, settings).sessions.map { it.resumeTarget.sessionId })
    }
}
