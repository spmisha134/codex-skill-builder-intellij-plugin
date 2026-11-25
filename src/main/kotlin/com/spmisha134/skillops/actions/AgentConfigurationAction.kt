package com.spmisha134.skillops.actions

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.PathManager
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.spmisha134.skillops.agentconfig.discovery.AgentConfigurationDiscovery
import com.spmisha134.skillops.agentconfig.io.SafeConfigurationWriter
import com.spmisha134.skillops.agentconfig.model.AgentOverview
import com.spmisha134.skillops.agentconfig.policy.PromptReductionPlanner
import com.spmisha134.skillops.agentconfig.policy.SafetyPolicyCompiler
import com.spmisha134.skillops.agentconfig.service.PromptReductionService
import com.spmisha134.skillops.agentconfig.service.SafetyPolicyService
import com.spmisha134.skillops.agentconfig.service.NativeSettingService
import com.spmisha134.skillops.agentconfig.ui.AgentConfigurationDialog
import com.spmisha134.skillops.agentconfig.ui.SafetyRuleWorkflow
import java.nio.file.Path

class AgentConfigurationAction : AnAction() {
    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val discovery = AgentConfigurationDiscovery()
        val root = project.basePath?.let(Path::of)
        ProgressManager.getInstance().run(object : Task.Modal(project, "Inspecting agent configuration", true) {
            private lateinit var overviews: List<AgentOverview>
            override fun run(indicator: com.intellij.openapi.progress.ProgressIndicator) {
                indicator.text = "Checking Codex, Claude Code, and Gemini CLI…"
                overviews = discovery.discover(root)
            }
            override fun onSuccess() {
                val writer = SafeConfigurationWriter(Path.of(PathManager.getSystemPath(), "skillops", "configuration-backups"))
                AgentConfigurationDialog(
                    project, overviews, discovery, PromptReductionPlanner(), PromptReductionService(writer),
                    SafetyRuleWorkflow(SafetyPolicyCompiler(), SafetyPolicyService(writer)), NativeSettingService(writer), writer,
                ).show()
            }
        })
    }
}
