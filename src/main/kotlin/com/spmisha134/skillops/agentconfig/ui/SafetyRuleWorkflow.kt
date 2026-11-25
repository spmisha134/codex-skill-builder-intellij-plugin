package com.spmisha134.skillops.agentconfig.ui

import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.FormBuilder
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.ConfigScope
import com.spmisha134.skillops.agentconfig.model.SafetyPolicyPlan
import com.spmisha134.skillops.agentconfig.policy.SafetyPolicyCompiler
import com.spmisha134.skillops.agentconfig.service.SafetyPolicyService
import com.spmisha134.skillops.presentation.NotificationPresenter
import java.nio.file.Path
import javax.swing.JComponent

class SafetyRuleWorkflow(
    private val compiler: SafetyPolicyCompiler,
    private val service: SafetyPolicyService,
) {
    fun show(project: Project, agent: AgentKind, onApplied: () -> Unit = {}) {
        val editor = SafetyPolicyDialog(project, agent, project.basePath?.let(Path::of), compiler)
        if (!editor.showAndGet()) return
        val preparePlan = editor.preparePlan()

        ProgressManager.getInstance().run(object : Task.Modal(project, "Preparing Safety Rule", true) {
            private lateinit var plan: SafetyPolicyPlan

            override fun run(indicator: ProgressIndicator) {
                plan = preparePlan()
            }

            override fun onSuccess() {
                if (ReviewDialog(project, plan).showAndGet()) apply(project, plan, onApplied)
            }

            override fun onThrowable(error: Throwable) {
                Messages.showErrorDialog(project, error.message ?: "Could not prepare the rule.", "Safety Rule")
            }
        })
    }

    private fun apply(project: Project, plan: SafetyPolicyPlan, onApplied: () -> Unit) {
        ProgressManager.getInstance().run(object : Task.Modal(project, "Saving Safety Rule", false) {
            override fun run(indicator: ProgressIndicator) = service.applyAll(listOf(plan))

            override fun onSuccess() {
                val activation = if (plan.requiresNewSession) "Start a new session to load it."
                    else "Claude Code reloads its permission settings."
                NotificationPresenter.showInfo(project, "${plan.agent.displayName} safety rule saved. $activation")
                onApplied()
            }

            override fun onThrowable(error: Throwable) {
                NotificationPresenter.showError(project, "Could not save the safety rule: ${error.message ?: error.javaClass.simpleName}")
            }
        })
    }

    private class ReviewDialog(project: Project, private val plan: SafetyPolicyPlan) : DialogWrapper(project) {
        private val nativeDetails = JBScrollPane(JBTextArea(8, 54).apply {
            isEditable = false
            text = "${plan.target}\n\n" + plan.nativeEntries.joinToString("\n\n")
            caretPosition = 0
        }).apply { isVisible = false }

        init {
            title = "Review ${plan.agent.displayName} Safety Rule"
            setOKButtonText("Apply Rule")
            init()
        }

        override fun createCenterPanel(): JComponent = FormBuilder.createFormBuilder()
            .addLabeledComponent("Rule", readOnlyText(plan.policy.title, 1))
            .addLabeledComponent("Scope", readOnlyText(if (plan.scope == ConfigScope.PROJECT) "Current project" else "User settings", 1))
            .apply {
                if (plan.paths.isNotEmpty()) {
                    addLabeledComponent("Paths", JBScrollPane(readOnlyText(plan.paths.joinToString("\n"), 3)))
                }
                if (plan.commandPrefixes.isNotEmpty()) {
                    addLabeledComponent("Command prefixes", readOnlyText(plan.commandPrefixes.joinToString(", "), 2))
                }
            }
            .addLabeledComponent("Coverage", readOnlyText(plan.boundary, 2))
            .addLabeledComponent("Activation", readOnlyText(if (plan.requiresNewSession) "Next session" else "Permission settings reload automatically", 1))
            .addComponent(JBCheckBox("Show Native Details").apply {
                addActionListener {
                    nativeDetails.isVisible = isSelected
                    pack()
                }
            })
            .addComponent(nativeDetails)
            .panel

        private fun readOnlyText(value: String, rows: Int) = JBTextArea(rows, 48).apply {
            text = value
            isEditable = false
            isOpaque = false
            lineWrap = true
            wrapStyleWord = true
        }
    }
}
