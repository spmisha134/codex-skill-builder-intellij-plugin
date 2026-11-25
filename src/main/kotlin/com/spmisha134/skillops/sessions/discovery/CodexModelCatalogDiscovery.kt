package com.spmisha134.skillops.sessions.discovery

import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class CodexModelCatalogDiscovery(
    private val userHomePath: Path = Paths.get(System.getProperty("user.home")),
) {
    fun discover(codexHomePath: String): List<String> {
        val cachePath = resolveCodexHomePath(codexHomePath).resolve(MODELS_CACHE_FILE)
        if (!Files.isRegularFile(cachePath) || Files.isSymbolicLink(cachePath)) return emptyList()
        if (Files.size(cachePath) > MAX_CACHE_BYTES) return emptyList()

        return Files.newBufferedReader(cachePath).use { reader ->
            val root = JsonParser.parseReader(reader).takeIf { it.isJsonObject }?.asJsonObject
                ?: return emptyList()
            val models = root.getAsJsonArray("models") ?: return emptyList()
            models.mapNotNull { element ->
                val model = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val visibility = model.get("visibility")
                    ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                    ?.asString
                if (visibility != null && visibility != LIST_VISIBILITY) return@mapNotNull null
                model.get("slug")
                    ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                    ?.asString
                    ?.trim()
                    ?.takeIf(String::isNotEmpty)
            }.distinct()
        }
    }

    private fun resolveCodexHomePath(configuredPath: String): Path {
        val trimmed = configuredPath.trim()
        return when {
            trimmed == "~" -> userHomePath
            trimmed.startsWith("~/") -> userHomePath.resolve(trimmed.removePrefix("~/"))
            else -> Paths.get(trimmed)
        }.toAbsolutePath().normalize()
    }

    companion object {
        private const val MODELS_CACHE_FILE = "models_cache.json"
        private const val LIST_VISIBILITY = "list"
        private const val MAX_CACHE_BYTES = 5L * 1024 * 1024
    }
}
