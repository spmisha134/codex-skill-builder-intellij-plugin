package com.spmisha134.skillops.agentconfig.ui

import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.table.JBTable
import com.spmisha134.skillops.agentconfig.discovery.AgentConfigurationDiscovery
import com.spmisha134.skillops.agentconfig.model.AgentOverview
import com.spmisha134.skillops.agentconfig.model.EnforcementLevel
import com.spmisha134.skillops.agentconfig.model.PromptReductionPlan
import com.spmisha134.skillops.agentconfig.model.NativeSettingPlan
import com.spmisha134.skillops.agentconfig.policy.PromptReductionPlanner
import com.spmisha134.skillops.agentconfig.service.PromptReductionService
import com.spmisha134.skillops.agentconfig.service.NativeSettingService
import com.spmisha134.skillops.agentconfig.io.SafeConfigurationWriter
import com.spmisha134.skillops.presentation.NotificationPresenter
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.GridLayout
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.Action
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JSplitPane
import javax.swing.ListSelectionModel
import javax.swing.JMenuItem
import javax.swing.JPopupMenu
import javax.swing.table.AbstractTableModel

class AgentConfigurationDialog(
    private val project: Project,
    overviews: List<AgentOverview>,
    private val discovery: AgentConfigurationDiscovery,
    private val planner: PromptReductionPlanner,
    private val promptService: PromptReductionService,
    private val safetyRules: SafetyRuleWorkflow,
    private val settingService: NativeSettingService,
    private val configurationWriter: SafeConfigurationWriter,
) : DialogWrapper(project) {
    private val projectRoot = project.basePath?.let(Path::of)
    private val model = OverviewTableModel(overviews)
    private val table = JBTable(model)
    private val details = JBTextArea().apply { isEditable = false; lineWrap = true; wrapStyleWord = true }
    private val openSource = JButton("Open Source")
    private val refresh = JButton("Refresh")
    private val reducePrompts = JButton("Reduce Approval Prompts Safely")
    private val addPolicy = JButton("Safety Rules…")
    private val changeSetting = JButton("Change Default Model")
    private val revertChange = JButton("Revert Last SkillOps Change")
    private val more = JButton("More…")

    init {
        title = "Agent Settings & Safety"
        init()
        table.selectionModel.selectionMode = ListSelectionModel.SINGLE_SELECTION
        table.autoCreateRowSorter = true
        table.selectionModel.addListSelectionListener { showSelection() }
        openSource.addActionListener { openSource() }
        refresh.addActionListener { refresh() }
        reducePrompts.addActionListener { reducePrompts() }
        addPolicy.addActionListener { selected()?.let { safetyRules.show(project, it.agent, ::refresh) } }
        changeSetting.addActionListener { changeDefaultModel() }
        revertChange.addActionListener { revertLastChange() }
        more.addActionListener { showMoreMenu() }
        if (table.rowCount > 0) table.setRowSelectionInterval(0, 0)
    }

    override fun createCenterPanel(): JComponent = JBPanel<JBPanel<*>>(BorderLayout(0, 8)).apply {
        preferredSize = Dimension(1050, 580)
        add(JBLabel("Native agent configuration remains the source of truth. Protection labels describe agent-initiated actions only."), BorderLayout.NORTH)
        add(JSplitPane(JSplitPane.VERTICAL_SPLIT).apply {
            resizeWeight = 0.42
            topComponent = JBScrollPane(table)
            bottomComponent = JBScrollPane(details)
        }, BorderLayout.CENTER)
        add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply {
            add(JBPanel<JBPanel<*>>(GridLayout(1, 3, 8, 0)).apply { add(reducePrompts); add(addPolicy); add(more) }, BorderLayout.WEST)
            add(JBPanel<JBPanel<*>>(GridLayout(1, 2, 8, 0)).apply { add(refresh); add(openSource) }, BorderLayout.EAST)
        }, BorderLayout.SOUTH)
    }

    override fun createActions(): Array<Action> = arrayOf(cancelAction)

    private fun selected(): AgentOverview? {
        val row = table.selectedRow
        return if (row < 0) null else model.at(table.convertRowIndexToModel(row))
    }

    private fun showMoreMenu() {
        JPopupMenu().apply {
            add(JMenuItem("Change Default Model").apply { addActionListener { changeDefaultModel() } })
            addSeparator()
            add(JMenuItem("Revert Last SkillOps Change").apply { addActionListener { revertLastChange() } })
        }.show(more, 0, more.height)
    }

    private fun showSelection() {
        val overview = selected()
        addPolicy.isEnabled = overview != null
        openSource.isEnabled = overview?.sources?.any { it.exists && it.readable } == true
        details.text = overview?.let(::formatDetails) ?: "Select an agent."
        details.caretPosition = 0
    }

    private fun formatDetails(value: AgentOverview): String = buildString {
        appendLine("${value.agent.displayName} — ${value.availability}${value.version?.let { " ($it)" }.orEmpty()}")
        appendLine("Configuration: ${value.categorySummary}")
        appendLine("Restrictions: ${value.protectionSummary}")
        appendLine()
        appendLine("Native sources (higher/narrower settings may override broader defaults):")
        value.sources.forEach { source -> appendLine("• ${source.scope}: ${source.path} — ${source.summary}") }
        if (value.warnings.isNotEmpty()) { appendLine(); value.warnings.forEach { appendLine("Warning: $it") } }
        appendLine()
        append("Changes affect new agent sessions; SkillOps does not alter running sessions.")
    }

    private fun openSource() {
        val source = selected()?.sources?.firstOrNull { it.exists && it.readable } ?: return
        LocalFileSystem.getInstance().refreshAndFindFileByNioFile(source.path)?.let { OpenFileDescriptor(project, it).navigate(true) }
    }

    private fun refresh() {
        ProgressManager.getInstance().run(object : Task.Modal(project, "Refreshing agent configuration", true) {
            private lateinit var values: List<AgentOverview>
            override fun run(indicator: com.intellij.openapi.progress.ProgressIndicator) { values = discovery.discover(projectRoot) }
            override fun onSuccess() { model.replace(values); if (table.rowCount > 0) table.setRowSelectionInterval(0, 0); showSelection() }
        })
    }

    private fun reducePrompts() {
        val dialog = PromptReductionDialog(project, projectRoot, planner)
        if (!dialog.showAndGet()) return
        val plans = try { dialog.plans() } catch (error: IllegalArgumentException) {
            Messages.showErrorDialog(project, error.message, "Unsafe Approval Rule"); return
        }
        if (plans.isEmpty()) { Messages.showInfoMessage(project, "Select at least one agent.", "No Agent Selected"); return }
        if (plans.none { it.target != null && it.nativeEntry != null }) {
            Messages.showInfoMessage(project, plans.joinToString("\n") { "${it.agent.displayName}: ${it.limitation}" }, "No Safe Mapping Available")
            return
        }
        val review = review(plans)
        if (Messages.showYesNoDialog(project, review, "Confirm Native Configuration Change", "Apply", "Cancel", null) != Messages.YES) return
        try {
            promptService.applyAll(plans)
            NotificationPresenter.showInfo(project, activationMessage(plans.any { it.requiresNewSession }))
            refresh()
        } catch (error: Exception) {
            NotificationPresenter.showError(project, "No further changes were applied: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun changeDefaultModel() {
        val dialog = NativeSettingDialog(project, projectRoot, settingService)
        if (!dialog.showAndGet()) return
        val plans = try { dialog.plans() } catch (error: Exception) {
            Messages.showErrorDialog(project, error.message, "Setting Could Not Be Planned"); return
        }
        if (plans.isEmpty()) { Messages.showInfoMessage(project, "Select at least one agent.", "No Agent Selected"); return }
        if (Messages.showYesNoDialog(project, settingReview(plans), "Review Default Model", "Apply", "Cancel", null) != Messages.YES) return
        try {
            settingService.applyAll(plans)
            NotificationPresenter.showInfo(project, "Default model values were saved. They apply to new sessions unless an environment variable or CLI option overrides them.")
            refresh()
        } catch (error: Exception) {
            NotificationPresenter.showError(project, "No setting changes were applied: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun revertLastChange() {
        val change = configurationWriter.revertibleOperations().firstOrNull()
        if (change == null) {
            Messages.showInfoMessage(project, "There are no SkillOps-managed configuration changes available to revert.", "Nothing to Revert")
            return
        }
        val confirmation = "Restore the previous bytes for:\n${change.targets.joinToString("\n")}\n\nSkillOps will stop if any file changed after its managed update."
        if (Messages.showYesNoDialog(project, confirmation, "Revert SkillOps Change", "Revert", "Cancel", null) != Messages.YES) return
        try {
            configurationWriter.revert(change)
            NotificationPresenter.showInfo(project, "Restored the previous configuration. Start a new agent session if the setting was already loaded.")
            refresh()
        } catch (error: Exception) {
            NotificationPresenter.showError(project, "Could not revert the configuration: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun settingReview(plans: List<NativeSettingPlan>): String = buildString {
        appendLine("Review the native default setting:")
        plans.forEach { plan ->
            appendLine()
            appendLine("${plan.agent.displayName}: ${plan.setting} = '${plan.value}'")
            appendLine("Target: ${plan.target}")
            appendLine("Before: ${plan.before.lineSequence().firstOrNull { it.contains(plan.setting.substringAfterLast('.')) } ?: "(unset)"}")
            appendLine("After: ${plan.after.lineSequence().firstOrNull { it.contains(plan.setting.substringAfterLast('.')) } ?: "updated native setting"}")
            appendLine("Static default only; CLI flags, environment variables, or managed policy can override it.")
        }
        append("Changes are saved after confirmation and apply to newly opened sessions.")
    }

    private fun activationMessage(restartNeeded: Boolean): String = if (restartNeeded) {
        "Codex/Gemini changes need a new session or restart; Claude permission settings reload automatically."
    } else "Claude permission settings reload automatically."

    private fun review(plans: List<PromptReductionPlan>): String = buildString {
        appendLine("Review the exact native changes:")
        plans.forEach { plan ->
            appendLine()
            appendLine("${plan.agent.displayName}: ${plan.enforcement.displayName}")
            appendLine("Target: ${plan.target ?: "No safe target"}")
            plan.nativeEntry?.let { appendLine("Add: $it") }
            appendLine("Matches: '${plan.command}' and provider-matched arguments after that prefix.")
            appendLine("Does not match: a different command or sibling subcommand.")
            appendLine(plan.limitation)
        }
        appendLine()
        append("Only the reviewed command prefix is allowed. Push, destructive Git, sensitive files, external writes, and network access are unchanged.")
    }

    private class OverviewTableModel(private var values: List<AgentOverview>) : AbstractTableModel() {
        private val columns = arrayOf("Agent", "Status", "Version", "Configuration", "Protection")
        override fun getRowCount() = values.size
        override fun getColumnCount() = columns.size
        override fun getColumnName(column: Int) = columns[column]
        override fun getValueAt(row: Int, column: Int): Any = with(values[row]) {
            when (column) { 0 -> agent.displayName; 1 -> availability.name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase); 2 -> version ?: "—"; 3 -> categorySummary; else -> protectionSummary }
        }
        fun at(row: Int) = values.getOrNull(row)
        fun replace(newValues: List<AgentOverview>) { values = newValues; fireTableDataChanged() }
    }
}
