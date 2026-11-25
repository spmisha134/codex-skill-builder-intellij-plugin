package com.spmisha134.skillops.sessions.service

import com.spmisha134.skillops.insights.settings.SkillOpsInsightsSettings
import com.spmisha134.skillops.sessions.discovery.CodexModelCatalogDiscovery
import com.spmisha134.skillops.sessions.model.CodexModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files

class CodexModelCatalogServiceTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `uses dynamic local cache models when available`() {
        val codexHome = temporaryFolder.newFolder("dynamic-codex").toPath()
        Files.writeString(
            codexHome.resolve("models_cache.json"),
            """{"models":[{"slug":"gpt-dynamic","visibility":"list"}]}""",
        )

        val result = CodexModelCatalogService(CodexModelCatalogDiscovery()).load(
            SkillOpsInsightsSettings(codexHomePath = codexHome.toString()),
        )

        assertEquals(listOf("gpt-dynamic"), result.modelNames)
        assertTrue(result.fromLocalCache)
    }

    @Test
    fun `uses static models when local cache is malformed`() {
        val codexHome = temporaryFolder.newFolder("malformed-codex").toPath()
        Files.writeString(codexHome.resolve("models_cache.json"), "not-json")

        val result = CodexModelCatalogService(CodexModelCatalogDiscovery()).load(
            SkillOpsInsightsSettings(codexHomePath = codexHome.toString()),
        )

        assertEquals(CodexModelCatalog.FALLBACK_MODELS, result.modelNames)
        assertFalse(result.fromLocalCache)
        assertTrue(result.warning?.isNotBlank() == true)
    }
}
