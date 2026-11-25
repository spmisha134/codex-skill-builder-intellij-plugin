package com.spmisha134.skillops.agentconfig.ui

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBPanel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.FormBuilder
import com.spmisha134.skillops.agentconfig.model.AgentKind
import com.spmisha134.skillops.agentconfig.model.ConfigScope
import com.spmisha134.skillops.agentconfig.model.SafetyPolicy
import com.spmisha134.skillops.agentconfig.model.SafetyPolicyPlan
import com.spmisha134.skillops.agentconfig.policy.SafetyPolicyCompiler
import java.awt.BorderLayout
import java.nio.file.Path
import javax.swing.DefaultComboBoxModel
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JFileChooser

class SafetyPolicyDialog(
    project: Project,
    private val agent: AgentKind,
    private val projectRoot: Path?,
    private val compiler: SafetyPolicyCompiler,
) : DialogWrapper(project) {
    private val rules = SafetyPolicy.entries.filter { compiler.supportedScopes(agent, it, projectRoot != null).isNotEmpty() }
    private val rule = ComboBox(DefaultComboBoxModel(rules.map { it.title }.toTypedArray()))
    private val scope = ComboBox<String>()
    private var scopes = emptyList<ConfigScope>()
    private val explanation = JBTextArea(2, 48).apply {
        isEditable = false
        isOpaque = false
        lineWrap = true
        wrapStyleWord = true
    }
    private val paths = JBTextArea(4, 42)
    private val command = JBTextField(42)
    private val pathsPanel = JBPanel<JBPanel<*>>(BorderLayout(8, 4)).apply {
        add(JBLabel("Project-relative paths, one per line"), BorderLayout.NORTH)
        add(JBScrollPane(paths), BorderLayout.CENTER)
        add(JButton("Choose…").apply { addActionListener { choosePaths() } }, BorderLayout.EAST)
    }
    private val commandPanel = FormBuilder.createFormBuilder()
        .addLabeledComponent("Command prefix", command)
        .panel
    private val selectedRule get() = rules[rule.selectedIndex]

    init {
        title = "${agent.displayName} Safety Rules"
        setOKButtonText("Review Rule")
        rule.addActionListener {
            updateFields()
            pack()
        }
        updateFields()
        init()
    }

    override fun createCenterPanel(): JComponent = FormBuilder.createFormBuilder()
        .addLabeledComponent("Rule", rule)
        .addComponent(explanation)
        .addLabeledComponent("Scope", scope)
        .addComponent(pathsPanel)
        .addComponent(commandPanel)
        .panel

    override fun doValidate(): ValidationInfo? = when {
        selectedRule.needsPath && paths.text.isBlank() -> ValidationInfo("Choose at least one protected path.", paths)
        selectedRule.needsCommand && command.text.isBlank() -> ValidationInfo("Enter the command prefix to block.", command)
        else -> null
    }

    fun preparePlan(): () -> SafetyPolicyPlan {
        val policy = selectedRule
        val projectScope = scopes[scope.selectedIndex] == ConfigScope.PROJECT
        val input = when {
            selectedRule.needsPath -> paths.text.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
            selectedRule.needsCommand -> listOf(command.text.trim())
            else -> emptyList()
        }
        return { compiler.compile(agent, policy, projectRoot, projectScope, input) }
    }

    private fun updateFields() {
        val previousScope = scopes.getOrNull(scope.selectedIndex)
        scopes = compiler.supportedScopes(agent, selectedRule, projectRoot != null)
        scope.model = DefaultComboBoxModel(scopes.map { if (it == ConfigScope.PROJECT) "Current project" else "User settings" }.toTypedArray())
        scope.selectedIndex = scopes.indexOf(previousScope).coerceAtLeast(0)
        scope.isEnabled = scopes.size > 1
        pathsPanel.isVisible = selectedRule.needsPath
        commandPanel.isVisible = selectedRule.needsCommand
        explanation.text = when (selectedRule) {
            SafetyPolicy.NO_GIT_PUSH -> "Block matching git push commands."
            SafetyPolicy.NO_DESTRUCTIVE_GIT -> "Block selected commands such as git reset --hard, git clean, and git restore."
            SafetyPolicy.PROTECTED_FILES -> "Block edits and writes to the selected files."
            SafetyPolicy.PROTECTED_DIRECTORIES -> "Block edits and writes inside the selected directories."
            SafetyPolicy.SENSITIVE_FILES -> "Block reads, edits, and writes to the selected files."
            SafetyPolicy.CUSTOM_RESTRICTION -> "Block a command by its starting words, such as npm publish."
        }
    }

    private fun choosePaths() {
        val root = projectRoot?.toAbsolutePath()?.normalize() ?: return
        val chooser = JFileChooser(root.toFile()).apply {
            isMultiSelectionEnabled = true
            fileSelectionMode = if (selectedRule == SafetyPolicy.PROTECTED_DIRECTORIES) JFileChooser.DIRECTORIES_ONLY else JFileChooser.FILES_ONLY
            dialogTitle = selectedRule.title
        }
        if (chooser.showOpenDialog(rootPane) == JFileChooser.APPROVE_OPTION) {
            val selected = chooser.selectedFiles.map { root.relativize(it.toPath().toAbsolutePath().normalize()).toString() }
            paths.text = (paths.text.lineSequence().filter(String::isNotBlank) + selected.asSequence()).distinct().joinToString("\n")
        }
    }
}
