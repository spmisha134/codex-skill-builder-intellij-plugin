package com.spmisha134.skillops.sessions.ui

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.components.JBTextArea
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.table.JBTable
import com.spmisha134.skillops.presentation.NotificationPresenter
import com.spmisha134.skillops.sessions.model.ClaudeResumePermissionMode
import com.spmisha134.skillops.sessions.model.ClaudeSession
import com.spmisha134.skillops.sessions.model.ClaudeSessionsResult
import com.spmisha134.skillops.sessions.model.SessionOperation
import com.spmisha134.skillops.sessions.terminal.ClaudeResumeCommand
import com.spmisha134.skillops.sessions.terminal.ClaudeSessionTerminalLauncher
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.datatransfer.StringSelection
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.ListSelectionModel
import javax.swing.event.DocumentEvent
import javax.swing.table.AbstractTableModel
import com.intellij.ui.components.JBPanel

class ClaudeSessionsDialog(
    private val project: Project,
    private val projectRoot: Path,
    private val result: ClaudeSessionsResult,
    private val launcher: ClaudeSessionTerminalLauncher = ClaudeSessionTerminalLauncher(),
    private val operation: SessionOperation = SessionOperation.RESUME,
) : DialogWrapper(project) {
    private val search = JBTextField()
    private val model = SessionTableModel(result.sessions, operation)
    private val table = JBTable(model)
    private val details = JBTextArea(5, 80).apply { isEditable = false; lineWrap = true; wrapStyleWord = true }
    private val copy = JButton("Copy Session ID")
    private val modelOverride = SessionModelOptions.comboBox(
        SessionModelOptions.options(SessionModelOptions.claudeAliases + result.sessions.mapNotNull { it.resumeTarget.modelName }),
    ) { refresh() }
    private val permissionMode = ComboBox<ResumePermissionOption<ClaudeResumePermissionMode>>().apply {
        model = javax.swing.DefaultComboBoxModel(ResumePermissionOptions.claude)
        addActionListener { refresh() }
    }
    private val continueButton = JButton("Continue Most Recent")
    private val pickerButton = JButton("Open Claude Session Picker")
    private val namedButton = JButton("Resume Named Session")

    init {
        title = if (operation == SessionOperation.FORK) "Fork Claude Session" else "Claude Sessions"
        setOKButtonText(if (operation == SessionOperation.FORK) "Fork Session" else "Resume Session")
        init()
        table.selectionModel.selectionMode = ListSelectionModel.SINGLE_SELECTION
        table.autoCreateRowSorter = true
        if (table.rowCount > 0) table.setRowSelectionInterval(0, 0)
        table.selectionModel.addListSelectionListener { refresh() }
        search.emptyText.text = "Search task, skill, session ID, or directory"
        search.document.addDocumentListener(object : DocumentAdapter() {
            override fun textChanged(event: DocumentEvent) { model.filter(search.text); if (table.rowCount > 0) table.setRowSelectionInterval(0, 0); refresh() }
        })
        copy.addActionListener { selected()?.resumeTarget?.sessionId?.let { CopyPasteManager.getInstance().setContents(StringSelection(it)) } }
        continueButton.addActionListener {
            runCommand(ClaudeResumeCommand.continueMostRecent(selectedPermissionMode(), selectedModel()), null)
        }
        pickerButton.addActionListener {
            runCommand(ClaudeResumeCommand.chooseSession(selectedPermissionMode(), selectedModel()), null)
        }
        namedButton.addActionListener {
            val name = Messages.showInputDialog(project, "Claude session name:", "Resume Named Session", null)
                ?.trim()
                ?.takeIf(String::isNotBlank)
            name?.let {
                runCommand(ClaudeResumeCommand.resumeNamed(it, selectedPermissionMode(), selectedModel()), null)
            }
        }
        refresh()
    }

    override fun createCenterPanel(): JComponent = JBPanel<JBPanel<*>>(BorderLayout(0, 8)).apply {
        preferredSize = Dimension(1000, 560)
        add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply { add(JBLabel("Search:"), BorderLayout.WEST); add(search, BorderLayout.CENTER) }, BorderLayout.NORTH)
        add(JBPanel<JBPanel<*>>(BorderLayout(0, 8)).apply {
            add(JBScrollPane(table), BorderLayout.CENTER)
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
                add(JBScrollPane(details), BorderLayout.CENTER)
            }, BorderLayout.SOUTH)
        }, BorderLayout.CENTER)
        add(JBPanel<JBPanel<*>>(FlowLayout(FlowLayout.RIGHT, 8, 0)).apply {
            if (operation == SessionOperation.RESUME) {
                add(continueButton); add(pickerButton); add(namedButton)
            }
            add(copy)
            result.warnings.joinToString(" ").takeIf(String::isNotBlank)?.let { add(JBLabel(it), 0) }
        }, BorderLayout.SOUTH)
    }

    override fun createActions() = arrayOf(okAction, cancelAction)

    override fun doOKAction() {
        val session = selected() ?: return
        if (operation == SessionOperation.FORK) {
            try {
                launcher.fork(
                    project,
                    session.resumeTarget.copy(modelName = selectedModel()),
                    projectRoot,
                    selectedPermissionMode(),
                )
                close(OK_EXIT_CODE)
            } catch (error: Throwable) {
                NotificationPresenter.showError(
                    project,
                    "Could not fork Claude session: ${error.message ?: error.javaClass.simpleName}",
                )
            }
        } else {
            runCommand(
                ClaudeResumeCommand.build(
                    session.resumeTarget.sessionId,
                    selectedModel(),
                    selectedPermissionMode(),
                ),
                session,
            )
        }
    }

    private fun runCommand(command: String, session: ClaudeSession?) {
        try {
            launcher.launch(project, session?.resumeTarget, projectRoot, command)
            close(OK_EXIT_CODE)
        } catch (error: Throwable) {
            NotificationPresenter.showError(project, "Could not resume Claude session: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun selected(): ClaudeSession? = table.selectedRow.takeIf { it >= 0 }?.let { model.sessionAt(table.convertRowIndexToModel(it)) }

    private fun refresh() {
        val session = selected()
        isOKActionEnabled = session != null
        copy.isEnabled = session != null
        modelOverride.isEnabled = session != null || operation == SessionOperation.RESUME
        permissionMode.isEnabled = session != null || operation == SessionOperation.RESUME
        details.text = session?.let(::formatDetails)
            ?: "Select a session to see its task and ${operation.name.lowercase()} command."
        details.caretPosition = 0
    }

    private fun formatDetails(session: ClaudeSession): String = buildString {
        appendLine("Task: ${session.initialPrompt ?: "(No task summary recorded)"}")
        if (operation == SessionOperation.FORK) {
            appendLine("Source project: ${sourceProjectName(session.resumeTarget.workingDirectory)}")
            appendLine("Source working directory: ${session.resumeTarget.workingDirectory ?: "(Not recorded)"}")
            appendLine("Target project: ${projectRoot.toAbsolutePath().normalize()}")
        } else {
            appendLine("Working directory: ${session.resumeTarget.workingDirectory ?: projectRoot}")
        }
        session.resumeTarget.modelName?.let { appendLine("Model: $it") }
        appendLine("What this allows: ${selectedPermissionOption().description}")
        append(
            "Command: " + if (operation == SessionOperation.FORK) {
                ClaudeResumeCommand.fork(
                    session.resumeTarget.sessionId,
                    selectedModel(),
                    selectedPermissionMode(),
                )
            } else {
                ClaudeResumeCommand.build(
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
            ?: ResumePermissionOptions.claude.first()

    private fun selectedPermissionMode(): ClaudeResumePermissionMode =
        selectedPermissionOption().mode as? ClaudeResumePermissionMode
            ?: ClaudeResumePermissionMode.RESTORE_SESSION

    private class SessionTableModel(
        private val all: List<ClaudeSession>,
        operation: SessionOperation,
    ) : AbstractTableModel() {
        private var rows = all
        private val columns = arrayOf(
            "Updated",
            if (operation == SessionOperation.FORK) "Source Project" else "Project",
            "Session",
            "Task",
            "Skill",
        )
        override fun getRowCount() = rows.size
        override fun getColumnCount() = columns.size
        override fun getColumnName(column: Int) = columns[column]
        override fun getValueAt(row: Int, column: Int): Any = rows[row].let {
            when (column) {
                0 -> DATE_FORMAT.format(Instant.ofEpochMilli(it.lastModifiedMs).atZone(ZoneId.systemDefault()))
                1 -> sourceProjectName(it.resumeTarget.workingDirectory)
                2 -> it.resumeTarget.sessionId.take(8)
                3 -> it.initialPrompt ?: "(No task summary)"
                else -> it.skillNames.distinctBy(String::lowercase).joinToString().ifBlank { "No skill" }
            }
        }
        fun sessionAt(row: Int) = rows.getOrNull(row)
        fun filter(query: String) { val q = query.trim().lowercase(); rows = if (q.isEmpty()) all else all.filter { s -> listOfNotNull(s.resumeTarget.sessionId, s.resumeTarget.workingDirectory?.toString(), s.initialPrompt, s.skillNames.joinToString()).any { it.lowercase().contains(q) } }; fireTableDataChanged() }
    }

    companion object {
        private val DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

        private fun sourceProjectName(path: Path?): String =
            path?.fileName?.toString()?.takeIf(String::isNotBlank) ?: path?.toString() ?: "Unknown"
    }
}
