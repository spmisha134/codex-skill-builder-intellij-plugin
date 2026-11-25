package com.spmisha134.skillops.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.spmisha134.skillops.presentation.NotificationPresenter
import com.spmisha134.skillops.sessions.ui.NewClaudeSessionDialog
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.spmisha134.skillops.insights.run.RunInsightsCanceledException
import com.spmisha134.skillops.insights.run.RunInsightsProgress
import com.spmisha134.skillops.insights.settings.SkillOpsInsightsSettingsState
import com.spmisha134.skillops.sessions.service.ClaudeSessionService
import java.nio.file.Path

class NewClaudeSessionAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(event: AnActionEvent) {
        event.presentation.isEnabledAndVisible = event.project?.basePath != null
    }

    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val projectRoot = project.basePath?.let(Path::of)
            ?: return NotificationPresenter.showError(project, "No project base path is available.")
        val settings = SkillOpsInsightsSettingsState.getInstance().settings.copy()
        ProgressManager.getInstance().run(object : Task.Modal(project, "Loading Claude Models", true) {
            private var observedModels = emptyList<String>()

            override fun run(indicator: ProgressIndicator) {
                observedModels = ClaudeSessionService().findProjectSessions(projectRoot, settings, object : RunInsightsProgress {
                    override fun update(message: String, completed: Int, total: Int) {
                        indicator.text = message
                    }

                    override fun checkCanceled() {
                        if (indicator.isCanceled) throw RunInsightsCanceledException()
                    }
                }).sessions.mapNotNull { it.resumeTarget.modelName }
            }

            override fun onSuccess() = showDialog()

            override fun onThrowable(error: Throwable) {
                if (error !is RunInsightsCanceledException) showDialog()
            }

            private fun showDialog() {
                NewClaudeSessionDialog(project, projectRoot, observedModels = observedModels).show()
            }
        })
    }
}
