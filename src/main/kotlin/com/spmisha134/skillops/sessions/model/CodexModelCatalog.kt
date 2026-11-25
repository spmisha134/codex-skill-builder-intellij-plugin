package com.spmisha134.skillops.sessions.model

data class CodexModelCatalog(
    val modelNames: List<String>,
    val fromLocalCache: Boolean,
    val warning: String? = null,
) {
    companion object {
        val FALLBACK_MODELS: List<String> = listOf("gpt-5-codex", "gpt-5")

        fun fallback(warning: String? = null): CodexModelCatalog =
            CodexModelCatalog(FALLBACK_MODELS, fromLocalCache = false, warning = warning)
    }
}
