package com.spmisha134.skillops.memory.presentation

/** Selects short excerpts from saved guidance without rendering links or code. */
object MemoryPreviewFormatter {
    private val frontMatter = Regex("""\A---[^\S\r\n]*\r?\n[\s\S]*?\r?\n---[^\S\r\n]*(?:\r?\n|\z)""")
    private val markdownLink = Regex("""!?\[([^\]]+)]\([^)]+\)""")
    private val heading = Regex("""^#{1,6}\s+""")
    private val listMarker = Regex("""^(?:[-*+] |\d+\. )""")
    private val storageMetadata = Regex(
        """^(?:rollout_(?:summary_)?file|rollout_path|source_path|thread_id|session_id|updated_at|recorded_at|cwd|git_branch)\s*[:=]""",
        RegexOption.IGNORE_CASE,
    )

    fun format(content: String, query: String): String {
        val excerpts = mutableListOf<Pair<String, String>>()
        val matches = mutableListOf<Pair<String, String>>()
        val search = query.trim()
        var fence: Char? = null
        var topic = ""
        for (rawLine in content.replaceFirst(frontMatter, "").lineSequence()) {
            val line = rawLine.trim()
            if (line.startsWith("```") || line.startsWith("~~~")) {
                if (fence == null) fence = line.first() else if (fence == line.first()) fence = null
                continue
            }
            if (fence != null || line.isBlank()) continue

            val text = line.replaceFirst(listMarker, "")
            if (storageMetadata.containsMatchIn(text) || text == "---") continue
            if (heading.containsMatchIn(text)) {
                topic = plainText(text.replaceFirst(heading, ""))
                continue
            }

            val guidance = plainText(text)
            if (guidance.isBlank()) continue
            val entry = topic to guidance
            if (excerpts.size < MAX_EXCERPTS) excerpts += entry
            if (search.isNotEmpty() &&
                (topic.contains(search, ignoreCase = true) || guidance.contains(search, ignoreCase = true))
            ) {
                matches += entry
            }
            if (matches.size == MAX_EXCERPTS || (search.isEmpty() && excerpts.size == MAX_EXCERPTS)) break
        }
        return buildString {
            var previousTopic = ""
            matches.ifEmpty { excerpts }.forEach { (entryTopic, guidance) ->
                if (isNotEmpty()) appendLine()
                if (entryTopic.isNotBlank() && entryTopic != previousTopic) appendLine(entryTopic)
                appendLine("• $guidance")
                previousTopic = entryTopic
            }
        }.trimEnd()
    }

    private fun plainText(markdown: String): String =
        markdown.replace(markdownLink, "$1").replace("`", "").replace("**", "").trim().let {
            if (it.length > MAX_LINE_LENGTH) it.take(MAX_LINE_LENGTH).trimEnd() + "…" else it
        }

    private const val MAX_EXCERPTS = 6
    private const val MAX_LINE_LENGTH = 220
}
