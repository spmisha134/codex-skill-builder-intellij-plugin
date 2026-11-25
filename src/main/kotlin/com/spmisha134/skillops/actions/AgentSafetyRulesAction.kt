package com.spmisha134.skillops.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.PathManager
import com.spmisha134.skillops.agentconfig.io.SafeConfigurationWriter
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.policy.SafetyPolicyCompiler
import com.spmisha134.skillops.agentconfig.service.SafetyPolicyService
import com.spmisha134.skillops.agentconfig.ui.SafetyRuleWorkflow
import java.nio.file.Path

abstract class AgentSafetyRulesAction(private val agent: AgentKind) : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(event: AnActionEvent) {
        event.presentation.isEnabled = event.project != null
    }

    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val writer = SafeConfigurationWriter(Path.of(PathManager.getSystemPath(), "skillops", "configuration-backups"))
        SafetyRuleWorkflow(SafetyPolicyCompiler(), SafetyPolicyService(writer)).show(project, agent)
    }
}

class CodexSafetyRulesAction : AgentSafetyRulesAction(AgentKind.CODEX)

class ClaudeSafetyRulesAction : AgentSafetyRulesAction(AgentKind.CLAUDE)

class GeminiSafetyRulesAction : AgentSafetyRulesAction(AgentKind.GEMINI)
