package com.spmisha134.skillops.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.spmisha134.skillops.insights.run.RunInsightsCanceledException
import com.spmisha134.skillops.insights.run.RunInsightsProgress
import com.spmisha134.skillops.insights.settings.SkillOpsInsightsSettingsState
import com.spmisha134.skillops.presentation.NotificationPresenter
import com.spmisha134.skillops.sessions.model.CodexModelCatalog
import com.spmisha134.skillops.sessions.model.CodexSessionsResult
import com.spmisha134.skillops.sessions.model.SessionOperation
import com.spmisha134.skillops.sessions.service.CodexSessionService
import com.spmisha134.skillops.sessions.ui.CodexSessionsDialog
import com.spmisha134.skillops.sessions.service.CodexModelCatalogService
import java.nio.file.Path

class ForkCodexSessionAction(
    private val sessionService: CodexSessionService = CodexSessionService(),
) : AnAction() {
    private val modelCatalogService = CodexModelCatalogService()

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(event: AnActionEvent) {
        event.presentation.isEnabledAndVisible = event.project?.basePath != null
    }

    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val projectRoot = project.basePath?.let(Path::of)
            ?: return NotificationPresenter.showError(project, "No project base path is available.")
        val settings = SkillOpsInsightsSettingsState.getInstance().settings.copy()

        ProgressManager.getInstance().run(
            object : Task.Modal(project, "Loading Codex sessions", true) {
                private lateinit var result: CodexSessionsResult

                private lateinit var catalog: CodexModelCatalog

                override fun run(indicator: ProgressIndicator) {
                    indicator.isIndeterminate = false
                    indicator.text = "Scanning local Codex sessions…"
                    result = sessionService.findForkableSessions(projectRoot, settings, object : RunInsightsProgress {
                        override fun update(message: String, completed: Int, total: Int) {
                            indicator.text = message
                            indicator.fraction = if (total > 0) completed.toDouble() / total else 0.0
                        }

                        override fun checkCanceled() {
                            if (indicator.isCanceled) throw RunInsightsCanceledException()
                        }
                    })
                    catalog = modelCatalogService.load(settings)
                }

                override fun onSuccess() {
                    if (result.sessions.isEmpty()) {
                        val details = result.warnings.joinToString("\n").takeIf(String::isNotBlank)
                        NotificationPresenter.showInfo(
                            project,
                            details ?: "No forkable Codex sessions were found.",
                        )
                    } else {
                        CodexSessionsDialog(
                            project,
                            projectRoot,
                            result,
                            operation = SessionOperation.FORK,
                            modelCatalog = catalog,
                        ).show()
                    }
                }

                override fun onThrowable(error: Throwable) {
                    if (error is RunInsightsCanceledException) return
                    NotificationPresenter.showError(
                        project,
                        "Could not load Codex sessions: ${error.message ?: error.javaClass.simpleName}",
                    )
                }
            },
        )
    }
}
