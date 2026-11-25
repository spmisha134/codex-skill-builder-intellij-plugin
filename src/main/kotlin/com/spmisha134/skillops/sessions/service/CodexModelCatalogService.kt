package com.spmisha134.skillops.sessions.service

import com.spmisha134.skillops.insights.settings.SkillOpsInsightsSettings
import com.spmisha134.skillops.sessions.discovery.CodexModelCatalogDiscovery
import com.spmisha134.skillops.sessions.model.CodexModelCatalog

class CodexModelCatalogService(
    private val discovery: CodexModelCatalogDiscovery = CodexModelCatalogDiscovery(),
) {
    fun load(settings: SkillOpsInsightsSettings): CodexModelCatalog = try {
        val models = discovery.discover(settings.normalized().codexHomePath)
        if (models.isEmpty()) {
            CodexModelCatalog.fallback("Codex's local model cache was unavailable or empty.")
        } else {
            CodexModelCatalog(models, fromLocalCache = true)
        }
    } catch (error: Exception) {
        CodexModelCatalog.fallback(
            "Could not read Codex's local model cache: ${error.message ?: error.javaClass.simpleName}",
        )
    }
}
