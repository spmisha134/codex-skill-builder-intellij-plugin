package com.spmisha134.skillops.sessions.ui

import com.intellij.openapi.ui.ComboBox
import javax.swing.DefaultComboBoxModel
import javax.swing.JTextField
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

object SessionModelOptions {
    const val DEFAULT_MODEL_OPTION = "No model override"

    /** Model aliases accepted by `claude --model`. Any full model name can also be typed. */
    val claudeAliases = listOf("sonnet", "opus", "haiku", "opusplan")

    fun options(modelNames: List<String>): Array<String> =
        (listOf(DEFAULT_MODEL_OPTION) + modelNames).distinct().toTypedArray()

    fun comboBox(options: Array<String>, onChange: () -> Unit = {}): ComboBox<String> =
        ComboBox(DefaultComboBoxModel(options)).apply {
            isEditable = true
            selectedItem = DEFAULT_MODEL_OPTION
            addActionListener { onChange() }
            (editor.editorComponent as? JTextField)?.document?.addDocumentListener(object : DocumentListener {
                override fun insertUpdate(event: DocumentEvent) = onChange()
                override fun removeUpdate(event: DocumentEvent) = onChange()
                override fun changedUpdate(event: DocumentEvent) = onChange()
            })
        }

    fun selectedModel(comboBox: ComboBox<String>): String? {
        val typed = (comboBox.editor.editorComponent as? JTextField)?.text ?: comboBox.selectedItem as? String
        return typed?.trim()?.takeUnless { it.isEmpty() || it == DEFAULT_MODEL_OPTION }
    }
}
