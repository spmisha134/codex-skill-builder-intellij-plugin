package com.spmisha134.skillops.sessions.ui

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.spmisha134.skillops.presentation.NotificationPresenter
import com.spmisha134.skillops.sessions.model.CodexModelCatalog
import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode
import com.spmisha134.skillops.sessions.terminal.CodexNewSessionCommand
import com.spmisha134.skillops.sessions.terminal.CodexSessionTerminalLauncher
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.GridLayout
import java.nio.file.Path
import javax.swing.Action
import javax.swing.JComponent

class NewCodexSessionDialog(
    private val project: Project,
    private val projectRoot: Path,
    private val launcher: CodexSessionTerminalLauncher = CodexSessionTerminalLauncher(),
    private val modelCatalog: CodexModelCatalog = CodexModelCatalog.fallback(),
) : DialogWrapper(project) {
    private val modelName = SessionModelOptions.comboBox(
        SessionModelOptions.options(modelCatalog.modelNames),
    ) { refreshPreview() }
    private val permissionMode = ComboBox<ResumePermissionOption<CodexResumePermissionMode>>().apply {
        model = javax.swing.DefaultComboBoxModel(ResumePermissionOptions.codexNew)
        addActionListener { refreshPreview() }
    }
    private val details = JBTextArea(5, 70).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
    }

    init {
        title = "New Codex Session"
        setOKButtonText("Start New Session")
        init()
        refreshPreview()
    }

    override fun createCenterPanel(): JComponent = JBPanel<JBPanel<*>>(BorderLayout(0, 8)).apply {
        preferredSize = Dimension(820, 300)
        add(JBLabel("Choose how the new Codex session may work. Nothing starts until you confirm."), BorderLayout.NORTH)
        add(JBPanel<JBPanel<*>>(BorderLayout(0, 8)).apply {
            add(JBPanel<JBPanel<*>>(GridLayout(2, 1, 0, 6)).apply {
                add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply {
                    add(JBLabel("Model:"), BorderLayout.WEST)
                    add(modelName, BorderLayout.CENTER)
                })
                add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply {
                    add(JBLabel("Session access:"), BorderLayout.WEST)
                    add(permissionMode, BorderLayout.CENTER)
                })
            }, BorderLayout.NORTH)
            add(JBScrollPane(details), BorderLayout.CENTER)
        }, BorderLayout.CENTER)
    }

    override fun createActions(): Array<Action> = arrayOf(okAction, cancelAction)

    override fun doOKAction() {
        try {
            launcher.launchNew(project, projectRoot, command())
            close(OK_EXIT_CODE)
        } catch (error: Throwable) {
            NotificationPresenter.showError(
                project,
                "Could not open Codex session: ${error.message ?: error.javaClass.simpleName}",
            )
        }
    }

    private fun refreshPreview() {
        val option = selectedPermissionOption()
        details.text = "What this allows:\n${option.description}\n\n" +
            "Model choices:\n${modelCatalogDescription()}\n\n" +
            "Working directory:\n$projectRoot\n\n" +
            "Command:\n${command()}"
        details.caretPosition = 0
    }

    private fun command(): String = CodexNewSessionCommand.build(selectedModel(), selectedPermissionMode())

    private fun selectedModel(): String? = SessionModelOptions.selectedModel(modelName)

    private fun modelCatalogDescription(): String = if (modelCatalog.fromLocalCache) {
        "Loaded ${modelCatalog.modelNames.size} models from Codex's local cache."
    } else {
        "Using built-in fallback models. ${modelCatalog.warning.orEmpty()}".trim()
    }

    private fun selectedPermissionOption(): ResumePermissionOption<*> =
        permissionMode.selectedItem as? ResumePermissionOption<*>
            ?: ResumePermissionOptions.codexNew.first()

    private fun selectedPermissionMode(): CodexResumePermissionMode =
        selectedPermissionOption().mode as? CodexResumePermissionMode
            ?: CodexResumePermissionMode.RESTORE_SESSION
}
