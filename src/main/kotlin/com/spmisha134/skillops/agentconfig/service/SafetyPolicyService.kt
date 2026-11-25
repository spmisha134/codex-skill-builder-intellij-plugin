package com.spmisha134.skillops.agentconfig.service

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.spmisha134.skillops.agentconfig.io.SafeConfigurationWriter
import com.spmisha134.skillops.agentconfig.io.NativeFileFingerprint
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.EnforcementLevel
import com.spmisha134.skillops.agentconfig.model.SafetyPolicyPlan
import java.nio.file.Files
import java.util.UUID

class SafetyPolicyService(private val writer: SafeConfigurationWriter) {
    fun applyAll(plans: List<SafetyPolicyPlan>) {
        val changes = plans.filter { it.enforcement != EnforcementLevel.UNSUPPORTED }.map { plan ->
            val target = requireNotNull(plan.target)
            require(NativeFileFingerprint.read(target) == plan.targetFingerprint) {
                "${target.fileName} changed after review began. Refresh and prepare the policy again."
            }
            val bytes = if (Files.exists(target)) Files.readAllBytes(target) else null
            val current = bytes?.toString(Charsets.UTF_8).orEmpty()
            val updated = when (plan.agent) {
                AgentKind.CLAUDE -> updateClaude(current, plan.nativeEntries)
                else -> appendEntries(current, plan.nativeEntries)
            }
            PlannedChange(target, bytes, updated, current, plan.targetFingerprint)
        }
        val written = mutableListOf<PlannedChange>()
        val operationId = UUID.randomUUID().toString()
        try {
            changes.forEach { change ->
                if (change.updated != change.current) {
                    require(NativeFileFingerprint.read(change.target) == change.fingerprint) {
                        "${change.target.fileName} changed while applying. The operation was stopped."
                    }
                    writer.write(change.target, change.updated, operationId)
                    written += change
                }
            }
        } catch (error: Exception) {
            written.asReversed().forEach { change ->
                runCatching { writer.restore(change.target, change.originalBytes) }.onFailure(error::addSuppressed)
            }
            throw error
        }
    }

    private data class PlannedChange(
        val target: java.nio.file.Path,
        val originalBytes: ByteArray?,
        val updated: String,
        val current: String,
        val fingerprint: String,
    )

    private fun appendEntries(current: String, entries: List<String>): String {
        val missing = entries.filterNot(current::contains)
        if (missing.isEmpty()) return current
        return buildString {
            if (current.isNotBlank()) append(current.trimEnd()).append("\n\n")
            appendLine("# SkillOps managed restrictions")
            missing.forEach { appendLine(it) }
        }
    }

    private fun updateClaude(current: String, entries: List<String>): String {
        val root = if (current.isBlank()) JsonObject() else JsonParser.parseString(current).asJsonObject
        val permissions = root.getAsJsonObject("permissions") ?: JsonObject().also { root.add("permissions", it) }
        val deny = permissions.getAsJsonArray("deny") ?: JsonArray().also { permissions.add("deny", it) }
        entries.filterNot { entry -> deny.any { it.isJsonPrimitive && it.asString == entry } }.forEach(deny::add)
        return GsonBuilder().setPrettyPrinting().create().toJson(root) + "\n"
    }
}
