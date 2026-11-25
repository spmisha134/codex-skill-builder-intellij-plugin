package com.spmisha134.skillops.memory.ui

import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.ui.table.JBTable
import com.spmisha134.skillops.memory.model.AgentMemory
import com.spmisha134.skillops.memory.model.MemoryDiscoveryResult
import com.spmisha134.skillops.memory.model.MemoryProvider
import com.spmisha134.skillops.memory.presentation.MemoryPreviewFormatter
import com.spmisha134.skillops.memory.service.MemoryExplorerService
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.GridLayout
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.swing.Action
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JSplitPane
import javax.swing.ListSelectionModel
import javax.swing.event.DocumentEvent
import javax.swing.table.AbstractTableModel

class MemoryExplorerDialog(
    private val project: Project,
    private val service: MemoryExplorerService,
    initialResult: MemoryDiscoveryResult,
    initialProvider: MemoryProvider,
) : DialogWrapper(project) {
    private val projectRoot = project.basePath?.let(java.nio.file.Path::of)
    private val search = JBTextField()
    private val provider = ComboBox(arrayOf("All agents", "Codex", "Claude Code"))
    private val scope = ComboBox(arrayOf("All scopes", "Project", "Global", "Unknown"))
    private val projectFilter = ComboBox(arrayOf("All projects", "Current project", "Other projects", "Unknown project"))
    private val model = MemoryTableModel(initialResult.memories, projectRoot)
    private val table = JBTable(model)
    private val memoryTitle = JBLabel()
    private val preview = JBTextArea().apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
    }
    private val warnings = JBLabel()
    private val openSource = JButton("Open Source")
    private val refresh = JButton("Refresh")
    private var removedExternally = false

    init {
        title = "Agent Memory Explorer"
        provider.selectedItem = initialProvider.displayName
        init()
        table.selectionModel.selectionMode = ListSelectionModel.SINGLE_SELECTION
        table.autoCreateRowSorter = true
        table.selectionModel.addListSelectionListener { showSelection() }
        search.emptyText.text = "Search names, content, project, or source"
        search.document.addDocumentListener(object : DocumentAdapter() {
            override fun textChanged(event: DocumentEvent) = applyFilters()
        })
        provider.addActionListener { applyFilters() }
        scope.addActionListener { applyFilters() }
        projectFilter.addActionListener { applyFilters() }
        openSource.addActionListener { openSelectedSource() }
        refresh.addActionListener { refresh() }
        showWarnings(initialResult)
        applyFilters()
    }

    override fun createCenterPanel(): JComponent = JBPanel<JBPanel<*>>(BorderLayout(0, 8)).apply {
        preferredSize = Dimension(1100, 650)
        add(JBPanel<JBPanel<*>>(GridLayout(1, 4, 8, 0)).apply {
            add(search)
            add(provider)
            add(projectFilter)
            add(scope)
        }, BorderLayout.NORTH)
        add(JSplitPane(JSplitPane.HORIZONTAL_SPLIT).apply {
            resizeWeight = 0.38
            leftComponent = JBScrollPane(table)
            rightComponent = JBPanel<JBPanel<*>>(BorderLayout(0, 6)).apply {
                add(memoryTitle, BorderLayout.NORTH)
                add(JBScrollPane(preview), BorderLayout.CENTER)
            }
        }, BorderLayout.CENTER)
        add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply {
            add(warnings, BorderLayout.CENTER)
            add(JBPanel<JBPanel<*>>(GridLayout(1, 2, 8, 0)).apply { add(refresh); add(openSource) }, BorderLayout.EAST)
        }, BorderLayout.SOUTH)
    }

    override fun createActions(): Array<Action> = arrayOf(cancelAction)

    private fun applyFilters() {
        model.filter(search.text, provider.selectedItem as String, projectFilter.selectedItem as String, scope.selectedItem as String)
        selectFirst()
    }

    private fun selected(): AgentMemory? {
        val row = table.selectedRow
        return if (row < 0) null else model.at(table.convertRowIndexToModel(row))
    }

    private fun selectFirst() {
        if (table.rowCount > 0) table.setRowSelectionInterval(0, 0) else showSelection()
    }

    private fun showSelection() {
        val memory = selected()
        openSource.isEnabled = memory != null
        memoryTitle.text = when {
            memory != null -> "Saved guidance · ${memory.kind}"
            removedExternally -> "Memory removed externally"
            else -> "No matching memories"
        }
        preview.text = memory?.let { MemoryPreviewFormatter.format(it.originalContent, search.text) }
            ?.ifBlank { "Open Source to inspect this memory." }.orEmpty()
        preview.caretPosition = 0
    }

    private fun openSelectedSource() {
        val memory = selected() ?: return
        LocalFileSystem.getInstance().refreshAndFindFileByNioFile(memory.source)?.let {
            OpenFileDescriptor(project, it).navigate(true)
        }
    }

    private fun refresh() {
        val previouslySelectedId = selected()?.id
        ProgressManager.getInstance().run(object : Task.Modal(project, "Refreshing agent memories", true) {
            private lateinit var result: MemoryDiscoveryResult
            override fun run(indicator: com.intellij.openapi.progress.ProgressIndicator) {
                indicator.text = "Reading local memory stores…"
                result = service.discover(projectRoot)
            }
            override fun onSuccess() {
                model.replace(result.memories)
                removedExternally = previouslySelectedId != null && result.memories.none { it.id == previouslySelectedId }
                model.filter(search.text, provider.selectedItem as String, projectFilter.selectedItem as String, scope.selectedItem as String)
                val modelRow = previouslySelectedId?.let(model::indexOfId)
                if (modelRow != null) {
                    val viewRow = table.convertRowIndexToView(modelRow)
                    if (viewRow >= 0) table.setRowSelectionInterval(viewRow, viewRow) else selectFirst()
                } else selectFirst()
                showWarnings(result)
            }
        })
    }

    private fun showWarnings(result: MemoryDiscoveryResult) {
        warnings.text = when {
            result.warnings.isNotEmpty() -> result.warnings.first() + if (result.warnings.size > 1) " (+${result.warnings.size - 1} more)" else ""
            result.memories.isEmpty() -> "No recognized local memories were found."
            else -> "${result.memories.size} local memor${if (result.memories.size == 1) "y" else "ies"} found. Read-only."
        }
    }

    private class MemoryTableModel(memories: List<AgentMemory>, private val currentProject: java.nio.file.Path?) : AbstractTableModel() {
        private var all = memories
        private var visible = memories
        private val columns = arrayOf("Agent", "Memory", "Project", "Scope", "Modified")
        override fun getRowCount() = visible.size
        override fun getColumnCount() = columns.size
        override fun getColumnName(column: Int) = columns[column]
        override fun getValueAt(row: Int, column: Int): Any = with(visible[row]) {
            when (column) {
                0 -> provider.displayName; 1 -> name; 2 -> projectName ?: "—"; 3 -> scope.name
                else -> lastModified?.atZone(ZoneId.systemDefault())?.format(DATE) ?: "—"
            }
        }
        fun at(row: Int) = visible.getOrNull(row)
        fun indexOfId(id: String) = visible.indexOfFirst { it.id == id }.takeIf { it >= 0 }
        fun replace(memories: List<AgentMemory>) { all = memories; visible = memories; fireTableDataChanged() }
        fun filter(query: String, providerName: String, projectName: String, scopeName: String) {
            val q = query.trim().lowercase()
            visible = all.filter { memory ->
                (providerName == "All agents" || memory.provider.displayName == providerName) &&
                    (scopeName == "All scopes" || memory.scope.name.equals(scopeName, true)) &&
                    matchesProject(memory, projectName) &&
                    (q.isEmpty() || listOf(memory.name, memory.kind, memory.originalContent, memory.source.toString(), memory.projectName.orEmpty(), memory.provider.displayName).any { it.lowercase().contains(q) })
            }
            fireTableDataChanged()
        }
        private fun matchesProject(memory: AgentMemory, filter: String): Boolean = when (filter) {
            "Current project" -> memory.projectPath != null && currentProject != null && memory.projectPath.normalize() == currentProject.normalize()
            "Other projects" -> memory.projectName != null && !(memory.projectPath != null && currentProject != null && memory.projectPath.normalize() == currentProject.normalize())
            "Unknown project" -> memory.projectName == null
            else -> true
        }
    }

    companion object { private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm") }
}
