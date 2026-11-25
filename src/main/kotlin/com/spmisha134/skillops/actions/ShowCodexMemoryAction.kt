package com.spmisha134.skillops.actions

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.spmisha134.skillops.memory.model.MemoryDiscoveryResult
import com.spmisha134.skillops.memory.model.MemoryProvider
import com.spmisha134.skillops.memory.service.MemoryExplorerService
import com.spmisha134.skillops.memory.ui.MemoryExplorerDialog
import java.nio.file.Path

open class ShowCodexMemoryAction(
    private val service: MemoryExplorerService = MemoryExplorerService(),
    private val initialProvider: MemoryProvider = MemoryProvider.CODEX,
) : AnAction() {
    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        ProgressManager.getInstance().run(object : Task.Modal(project, "Loading agent memories", true) {
            private lateinit var result: MemoryDiscoveryResult
            override fun run(indicator: com.intellij.openapi.progress.ProgressIndicator) {
                indicator.text = "Reading local memory stores…"
                result = service.discover(project.basePath?.let(Path::of))
            }
            override fun onSuccess() = MemoryExplorerDialog(project, service, result, initialProvider).show()
        })
    }
}
