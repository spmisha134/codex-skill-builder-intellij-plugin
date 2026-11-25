package com.spmisha134.skillops.sessions.ui

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.components.JBTextArea
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.table.JBTable
import com.spmisha134.skillops.presentation.NotificationPresenter
import com.spmisha134.skillops.sessions.model.CodexModelCatalog
import com.spmisha134.skillops.sessions.model.CodexSession
import com.spmisha134.skillops.sessions.model.CodexResumePermissionMode
import com.spmisha134.skillops.sessions.model.CodexSessionsResult
import com.spmisha134.skillops.sessions.model.SessionOperation
import com.spmisha134.skillops.sessions.terminal.CodexForkCommand
import com.spmisha134.skillops.sessions.terminal.CodexResumeCommand
import com.spmisha134.skillops.sessions.terminal.CodexSessionTerminalLauncher
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.datatransfer.StringSelection
import java.awt.event.ActionEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.swing.AbstractAction
import javax.swing.Action
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.KeyStroke
import javax.swing.ListSelectionModel
import javax.swing.event.DocumentEvent
import javax.swing.table.AbstractTableModel

class CodexSessionsDialog(
    private val project: Project,
    private val projectRoot: Path,
    private val result: CodexSessionsResult,
    private val launcher: CodexSessionTerminalLauncher = CodexSessionTerminalLauncher(),
    private val operation: SessionOperation = SessionOperation.RESUME,
    modelCatalog: CodexModelCatalog = CodexModelCatalog.fallback(),
) : DialogWrapper(project) {
    private val searchField = JBTextField()
    private val tableModel = SessionTableModel(result.sessions, operation)
    private val table = JBTable(tableModel)
    private val copyButton = JButton("Copy Session ID")
    private val detailsArea = JBTextArea(6, 80).apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
    }
    private val modelOverride = SessionModelOptions.comboBox(
        SessionModelOptions.options(modelCatalog.modelNames + result.sessions.mapNotNull { it.resumeTarget.modelName }),
    ) { updateDetails() }
    private val permissionMode = ComboBox<ResumePermissionOption<CodexResumePermissionMode>>().apply {
        model = javax.swing.DefaultComboBoxModel(ResumePermissionOptions.codex)
        addActionListener { selectedSession()?.let { detailsArea.text = formatDetails(it) } }
    }

    init {
        title = if (operation == SessionOperation.FORK) "Fork Codex Session" else "Codex Sessions"
        setOKButtonText(if (operation == SessionOperation.FORK) "Fork Session" else "Resume Session")
        init()
        table.selectionModel.selectionMode = ListSelectionModel.SINGLE_SELECTION
        table.autoCreateRowSorter = true
        table.columnModel.getColumn(0).preferredWidth = 145
        table.columnModel.getColumn(1).preferredWidth = 140
        table.columnModel.getColumn(2).preferredWidth = 90
        table.columnModel.getColumn(3).preferredWidth = 360
        table.columnModel.getColumn(4).preferredWidth = 110
        table.columnModel.getColumn(5).preferredWidth = 90
        if (table.rowCount > 0) table.setRowSelectionInterval(0, 0)
        table.selectionModel.addListSelectionListener { updateActions() }
        table.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(event: MouseEvent) {
                if (event.clickCount == 2 && selectedSession() != null) doOKAction()
            }
        })
        table.inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "resumeSession")
        table.actionMap.put("resumeSession", object : AbstractAction() {
            override fun actionPerformed(event: ActionEvent) = doOKAction()
        })
        searchField.emptyText.text = "Search task, skill, session ID, or directory"
        searchField.document.addDocumentListener(object : DocumentAdapter() {
            override fun textChanged(event: DocumentEvent) {
                tableModel.filter(searchField.text)
                if (table.rowCount > 0) table.setRowSelectionInterval(0, 0)
                updateActions()
            }
        })
        copyButton.addActionListener { copySelectedSessionId() }
        updateActions()
    }

    override fun createCenterPanel(): JComponent = JBPanel<JBPanel<*>>(BorderLayout(0, 8)).apply {
        preferredSize = Dimension(1000, 560)
        add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply {
            add(JBLabel("Search:"), BorderLayout.WEST)
            add(searchField, BorderLayout.CENTER)
        }, BorderLayout.NORTH)
        add(JBPanel<JBPanel<*>>(BorderLayout(0, 8)).apply {
            add(JBScrollPane(table), BorderLayout.CENTER)
            add(JBPanel<JBPanel<*>>(BorderLayout(0, 4)).apply {
                add(JBLabel("Selected session:"), BorderLayout.NORTH)
                add(JBPanel<JBPanel<*>>(BorderLayout(0, 4)).apply {
                    add(JBPanel<JBPanel<*>>(java.awt.GridLayout(2, 1, 0, 4)).apply {
                        add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply {
                            add(JBLabel("Model to use:"), BorderLayout.WEST)
                            add(modelOverride, BorderLayout.CENTER)
                        })
                        add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply {
                            add(JBLabel("Session access:"), BorderLayout.WEST)
                            add(permissionMode, BorderLayout.CENTER)
                        })
                    }, BorderLayout.NORTH)
                    add(JBScrollPane(detailsArea), BorderLayout.CENTER)
                }, BorderLayout.CENTER)
            }, BorderLayout.SOUTH)
        }, BorderLayout.CENTER)
        add(JBPanel<JBPanel<*>>(BorderLayout()).apply {
            val warning = result.warnings.joinToString(" ").takeIf(String::isNotBlank)
            if (warning != null) add(JBLabel(warning), BorderLayout.CENTER)
            add(copyButton, BorderLayout.EAST)
        }, BorderLayout.SOUTH)
    }

    override fun createActions(): Array<Action> = arrayOf(okAction, cancelAction)

    override fun doOKAction() {
        val session = selectedSession() ?: return
        try {
            val target = session.resumeTarget.copy(modelName = selectedModel())
            if (operation == SessionOperation.FORK) {
                launcher.fork(project, target, projectRoot, selectedPermissionMode())
            } else {
                launcher.resume(project, target, projectRoot, selectedPermissionMode())
            }
            close(OK_EXIT_CODE)
        } catch (error: Throwable) {
            NotificationPresenter.showError(
                project,
                "Could not ${operation.verb()} Codex session: ${error.message ?: error.javaClass.simpleName}",
            )
        }
    }

    private fun selectedSession(): CodexSession? {
        val viewRow = table.selectedRow
        if (viewRow < 0) return null
        return tableModel.sessionAt(table.convertRowIndexToModel(viewRow))
    }

    private fun copySelectedSessionId() {
        val sessionId = selectedSession()?.resumeTarget?.sessionId ?: return
        CopyPasteManager.getInstance().setContents(StringSelection(sessionId))
    }

    private fun updateActions() {
        val session = selectedSession()
        val hasSelection = session != null
        isOKActionEnabled = hasSelection
        copyButton.isEnabled = hasSelection
        modelOverride.isEnabled = hasSelection
        permissionMode.isEnabled = hasSelection
        updateDetails()
    }

    private fun updateDetails() {
        detailsArea.text = selectedSession()?.let(::formatDetails)
            ?: "Select a session to see its task and ${operation.verb()} command."
        detailsArea.caretPosition = 0
    }

    private fun formatDetails(session: CodexSession): String = buildString {
        appendLine("Title: ${session.title ?: "(No task summary recorded)"}")
        if (session.userPrompts.isNotEmpty()) {
            appendLine()
            appendLine("Prompts:")
            session.userPrompts.forEachIndexed { index, prompt ->
                appendLine("${index + 1}. $prompt")
                if (index < session.userPrompts.lastIndex) appendLine()
            }
        }
        appendLine()
        if (operation == SessionOperation.FORK) {
            appendLine("Source project:")
            appendLine(sourceProjectName(session.resumeTarget.workingDirectory))
            appendLine()
        }
        appendLine(if (operation == SessionOperation.FORK) "Source working directory:" else "Working directory:")
        appendLine(session.resumeTarget.workingDirectory ?: "(Not recorded)")
        if (operation == SessionOperation.FORK) {
            appendLine()
            appendLine("Target project:")
            appendLine(projectRoot.toAbsolutePath().normalize())
        }
        session.resumeTarget.modelName?.let {
            appendLine()
            appendLine("Model:")
            appendLine(it)
        }
        appendLine()
        appendLine("What this allows:")
        appendLine(selectedPermissionOption().description)
        appendLine()
        appendLine("Command:")
        append(
            if (operation == SessionOperation.FORK) {
                CodexForkCommand.build(
                    session.resumeTarget.sessionId,
                    projectRoot,
                    selectedModel(),
                    selectedPermissionMode(),
                )
            } else {
                CodexResumeCommand.build(
                    session.resumeTarget.sessionId,
                    selectedModel(),
                    selectedPermissionMode(),
                )
            },
        )
    }

    private fun selectedModel(): String? =
        SessionModelOptions.selectedModel(modelOverride)

    private fun selectedPermissionOption(): ResumePermissionOption<*> =
        permissionMode.selectedItem as? ResumePermissionOption<*>
            ?: ResumePermissionOptions.codex.first()

    private fun selectedPermissionMode(): CodexResumePermissionMode =
        selectedPermissionOption().mode as? CodexResumePermissionMode
            ?: CodexResumePermissionMode.RESTORE_SESSION

    private fun SessionOperation.verb(): String = name.lowercase()

    private class SessionTableModel(
        private val allSessions: List<CodexSession>,
        operation: SessionOperation,
    ) : AbstractTableModel() {
        private var sessions = allSessions
        private val columns = arrayOf(
            "Updated",
            if (operation == SessionOperation.FORK) "Source Project" else "Project",
            "Session",
            "Task",
            "Skill",
            "Tokens",
        )

        override fun getRowCount(): Int = sessions.size
        override fun getColumnCount(): Int = columns.size
        override fun getColumnName(column: Int): String = columns[column]
        override fun isCellEditable(rowIndex: Int, columnIndex: Int): Boolean = false

        override fun getValueAt(rowIndex: Int, columnIndex: Int): Any {
            val session = sessions[rowIndex]
            return when (columnIndex) {
                0 -> DATE_FORMAT.format(Instant.ofEpochMilli(session.lastModifiedMs).atZone(ZoneId.systemDefault()))
                1 -> sourceProjectName(session.resumeTarget.workingDirectory)
                2 -> session.resumeTarget.sessionId.take(8)
                3 -> session.title ?: "(No task summary)"
                4 -> session.skillNames.joinToString().ifBlank { "No skill" }
                else -> session.totalTokens?.let { "%,d".format(it) } ?: "—"
            }
        }

        fun sessionAt(row: Int): CodexSession? = sessions.getOrNull(row)

        fun filter(query: String) {
            val normalized = query.trim().lowercase()
            sessions = if (normalized.isEmpty()) allSessions else allSessions.filter { session ->
                listOfNotNull(
                    session.resumeTarget.sessionId,
                    session.resumeTarget.workingDirectory?.toString(),
                    session.title,
                    session.userPrompts.joinToString(" "),
                    session.skillNames.joinToString(" "),
                ).any { it.lowercase().contains(normalized) }
            }
            fireTableDataChanged()
        }
    }

    companion object {
        private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

        private fun sourceProjectName(path: Path?): String =
            path?.fileName?.toString()?.takeIf(String::isNotBlank) ?: path?.toString() ?: "Unknown"
    }
}
