package com.spmisha134.skillops.agentconfig.service

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.spmisha134.skillops.agentconfig.io.NativeFileFingerprint
import com.spmisha134.skillops.agentconfig.io.SafeConfigurationWriter
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.NativeSettingPlan
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

class NativeSettingService(
    private val writer: SafeConfigurationWriter,
    private val userHome: Path = Path.of(System.getProperty("user.home")),
) {
    fun plan(agents: List<AgentKind>, value: String, projectRoot: Path?, projectScope: Boolean): List<NativeSettingPlan> {
        val settingValue = value.trim()
        require(settingValue.isNotEmpty()) { "Enter a default model identifier." }
        require(settingValue.length <= 120 && settingValue.none(Char::isISOControl)) { "The model identifier contains unsupported characters." }
        return agents.map { agent ->
            val target = target(agent, projectRoot, projectScope)
            require(!Files.isSymbolicLink(target)) { "SkillOps will not manage a symbolic-link configuration file." }
            val originalBytes = if (Files.exists(target)) Files.readAllBytes(target) else null
            val before = originalBytes?.toString(Charsets.UTF_8).orEmpty()
            val after = when (agent) {
                AgentKind.CODEX -> updateTomlModel(before, settingValue)
                AgentKind.CLAUDE -> updateJsonModel(before, settingValue, gemini = false)
                AgentKind.GEMINI -> updateJsonModel(before, settingValue, gemini = true)
            }
            NativeSettingPlan(agent, target, if (agent == AgentKind.GEMINI) "model.name" else "model", settingValue, before, after, NativeFileFingerprint.ofBytes(originalBytes), originalBytes)
        }
    }

    fun applyAll(plans: List<NativeSettingPlan>) {
        plans.forEach { plan ->
            require(NativeFileFingerprint.read(plan.target) == plan.fingerprint) {
                "${plan.target.fileName} changed after review began. Refresh and prepare the setting again."
            }
        }
        val written = mutableListOf<NativeSettingPlan>()
        val operationId = UUID.randomUUID().toString()
        try {
            plans.forEach { plan ->
                require(NativeFileFingerprint.read(plan.target) == plan.fingerprint) {
                    "${plan.target.fileName} changed while applying. The operation was stopped."
                }
                if (plan.after != plan.before) {
                    writer.write(plan.target, plan.after, operationId)
                    written += plan
                }
            }
        } catch (error: Exception) {
            written.asReversed().forEach { plan ->
                runCatching { writer.restore(plan.target, plan.originalBytes) }
                    .onFailure(error::addSuppressed)
            }
            throw error
        }
    }

    private fun target(agent: AgentKind, project: Path?, projectScope: Boolean): Path {
        if (projectScope) requireNotNull(project) { "Open a project or choose user scope." }
        return when (agent) {
            AgentKind.CODEX -> if (projectScope) project!!.resolve(".codex/config.toml") else (System.getenv("CODEX_HOME")?.let(Path::of) ?: userHome.resolve(".codex")).resolve("config.toml")
            AgentKind.CLAUDE -> if (projectScope) project!!.resolve(".claude/settings.local.json") else (System.getenv("CLAUDE_CONFIG_DIR")?.let(Path::of) ?: userHome.resolve(".claude")).resolve("settings.json")
            AgentKind.GEMINI -> if (projectScope) project!!.resolve(".gemini/settings.json") else userHome.resolve(".gemini/settings.json")
        }
    }

    private fun updateTomlModel(source: String, value: String): String {
        val line = Regex("^\\s*model\\s*=.*$", RegexOption.IGNORE_CASE)
        val lines = source.lines().toMutableList()
        var inTopLevel = true
        var replaced = false
        for (index in lines.indices) {
            if (lines[index].trimStart().startsWith("[")) inTopLevel = false
            if (inTopLevel && line.matches(lines[index])) {
                lines[index] = "model = ${tomlString(value)}"
                replaced = true
            }
        }
        if (!replaced) lines.add(0, "model = ${tomlString(value)}")
        return lines.joinToString("\n").trimEnd() + "\n"
    }

    private fun updateJsonModel(source: String, value: String, gemini: Boolean): String {
        val root = if (source.isBlank()) JsonObject() else JsonParser.parseString(source).asJsonObject
        if (gemini) {
            val model = root.getAsJsonObject("model") ?: JsonObject().also { root.add("model", it) }
            model.addProperty("name", value)
        } else root.addProperty("model", value)
        return GsonBuilder().setPrettyPrinting().create().toJson(root) + "\n"
    }

    private fun tomlString(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""
}
