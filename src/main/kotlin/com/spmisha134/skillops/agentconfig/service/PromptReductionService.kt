package com.spmisha134.skillops.agentconfig.service

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.spmisha134.skillops.agentconfig.io.SafeConfigurationWriter
import com.spmisha134.skillops.agentconfig.io.NativeFileFingerprint
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.EnforcementLevel
import com.spmisha134.skillops.agentconfig.model.PromptReductionPlan
import java.nio.file.Files
import java.util.UUID

class PromptReductionService(private val writer: SafeConfigurationWriter) {
    fun applyAll(plans: List<PromptReductionPlan>) {
        val changes = plans.filter { it.enforcement != EnforcementLevel.UNSUPPORTED }.map { plan ->
            val target = requireNotNull(plan.target)
            val entry = requireNotNull(plan.nativeEntry)
            require(NativeFileFingerprint.read(target) == plan.targetFingerprint) {
                "${target.fileName} changed after review began. Refresh and prepare the change again."
            }
            val originalBytes = if (Files.exists(target)) Files.readAllBytes(target) else null
            val current = originalBytes?.toString(Charsets.UTF_8).orEmpty()
            val updated = when (plan.agent) {
                AgentKind.CLAUDE -> updateClaude(current, entry)
                else -> appendEntry(current, entry)
            }
            Change(target, originalBytes, current, updated, plan.targetFingerprint)
        }
        val written = mutableListOf<Change>()
        val operationId = UUID.randomUUID().toString()
        try {
            changes.forEach { change ->
                if (change.updated != change.current) {
                    require(NativeFileFingerprint.read(change.target) == change.expectedFingerprint) {
                        "${change.target.fileName} changed while applying. The operation was stopped."
                    }
                    writer.write(change.target, change.updated, operationId)
                    written += change
                }
            }
        } catch (error: Exception) {
            written.asReversed().forEach { change ->
                runCatching { writer.restore(change.target, change.originalBytes) }
                    .onFailure(error::addSuppressed)
            }
            throw error
        }
    }

    private data class Change(
        val target: java.nio.file.Path,
        val originalBytes: ByteArray?,
        val current: String,
        val updated: String,
        val expectedFingerprint: String,
    )

    private fun appendEntry(current: String, entry: String): String {
        if (current.contains(entry)) return current
        return buildString {
            if (current.isNotBlank()) append(current.trimEnd()).append("\n\n")
            append("# Managed by SkillOps: narrow routine-command approval\n")
            append(entry).append('\n')
        }
    }

    private fun updateClaude(current: String, entry: String): String {
        val root = if (current.isBlank()) JsonObject() else JsonParser.parseString(current).asJsonObject
        val permissions = root.getAsJsonObject("permissions") ?: JsonObject().also { root.add("permissions", it) }
        val allow = permissions.getAsJsonArray("allow") ?: JsonArray().also { permissions.add("allow", it) }
        if (allow.none { it.asString == entry }) allow.add(entry)
        return GsonBuilder().setPrettyPrinting().create().toJson(root) + "\n"
    }
}
