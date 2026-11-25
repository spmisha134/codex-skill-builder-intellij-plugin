package com.spmisha134.skillops.sessions.discovery

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files

class CodexModelCatalogDiscoveryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `reads listed models from local cache in provider order`() {
        val codexHome = temporaryFolder.newFolder("codex").toPath()
        Files.writeString(codexHome.resolve("models_cache.json"), """
            {
              "models": [
                {"slug":"gpt-dynamic-default","display_name":"Default","visibility":"list"},
                {"slug":"gpt-hidden","display_name":"Hidden","visibility":"hide"},
                {"slug":"gpt-dynamic-second","display_name":"Second","visibility":"list"},
                {"slug":"gpt-dynamic-default","display_name":"Duplicate","visibility":"list"}
              ]
            }
        """.trimIndent())

        val models = CodexModelCatalogDiscovery().discover(codexHome.toString())

        assertEquals(listOf("gpt-dynamic-default", "gpt-dynamic-second"), models)
    }

    @Test
    fun `returns empty when local cache does not exist`() {
        val codexHome = temporaryFolder.newFolder("missing-cache").toPath()

        assertEquals(emptyList<String>(), CodexModelCatalogDiscovery().discover(codexHome.toString()))
    }
}
