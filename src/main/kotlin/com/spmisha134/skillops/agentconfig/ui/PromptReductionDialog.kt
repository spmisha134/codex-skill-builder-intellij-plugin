package com.spmisha134.skillops.agentconfig.ui

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.components.JBTextField
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.PromptReductionPlan
import com.spmisha134.skillops.agentconfig.policy.PromptReductionPlanner
import java.awt.BorderLayout
import java.awt.GridLayout
import java.nio.file.Path
import javax.swing.JComponent

class PromptReductionDialog(
    project: Project,
    private val projectRoot: Path?,
    private val planner: PromptReductionPlanner,
) : DialogWrapper(project) {
    private val command = JBTextField("git status")
    private val projectScope = JBCheckBox("Current project only", true)
    private val agents = AgentKind.entries.associateWith { JBCheckBox(it.displayName, true) }

    init { title = "Reduce Approval Prompts Safely"; setOKButtonText("Review Change"); init() }

    override fun createCenterPanel(): JComponent = JBPanel<JBPanel<*>>(BorderLayout(0, 10)).apply {
        add(JBPanel<JBPanel<*>>(BorderLayout(8, 0)).apply {
            add(JBLabel("Exact routine command:"), BorderLayout.WEST)
            add(command, BorderLayout.CENTER)
        }, BorderLayout.NORTH)
        add(JBPanel<JBPanel<*>>(GridLayout(0, 1, 0, 4)).apply {
            add(JBLabel("Apply to:")); agents.values.forEach(::add); add(projectScope)
        }, BorderLayout.CENTER)
        add(JBLabel("Push, destructive Git, shell operators, network tools, and wildcards are refused."), BorderLayout.SOUTH)
    }

    fun plans(): List<PromptReductionPlan> = agents.filterValues { it.isSelected }.keys.map {
        planner.plan(it, command.text, projectRoot, projectScope.isSelected)
    }
}
