package com.github.jnegrete2005.rojointellijintegration.ui.dialogs

import com.github.jnegrete2005.rojointellijintegration.core.RojoDownloadService
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.TextBrowseFolderListener
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.panel
import java.awt.BorderLayout
import java.awt.Dimension
import javax.swing.JComponent
import javax.swing.JPanel

class RojoInstallPathDialog(
    project: Project,
    private val currentPath: String?
) : DialogWrapper(project) {

    private val projectRef = project
    private val defaultPath = RojoDownloadService.getDefaultInstallPath()
    private val pathField = TextFieldWithBrowseButton()
    private val useDefaultCheckbox = JBCheckBox("Use default folder")

    init {
        title = "Install Rojo"
        init()
    }

    override fun createCenterPanel(): JComponent {
        val descriptor = FileChooserDescriptor(true, false, false, false, false, false)
            .withTitle("Select Rojo Executable Path")
        pathField.addBrowseFolderListener(TextBrowseFolderListener(descriptor, projectRef))
        pathField.textField.columns = 42

        val initialPath = currentPath?.trim().orEmpty().ifBlank { defaultPath }
        pathField.text = initialPath

        useDefaultCheckbox.isSelected = true
        if (useDefaultCheckbox.isSelected) {
            pathField.text = defaultPath
        }
        updateFieldState()

        useDefaultCheckbox.addActionListener {
            if (useDefaultCheckbox.isSelected) {
                pathField.text = defaultPath
            }
            updateFieldState()
        }

        val content = panel {
            row("Install path:") {
                cell(pathField).resizableColumn()
            }
            row {
                cell(useDefaultCheckbox)
            }
        }

        return JPanel(BorderLayout()).apply { add(content, BorderLayout.CENTER) }
    }

    override fun getInitialSize(): Dimension {
        return Dimension(620, 170)
    }

    private fun updateFieldState() {
        val enabled = !useDefaultCheckbox.isSelected
        pathField.isEnabled = enabled
    }

    fun getSelectedPath(): String {
        val text = pathField.text.trim()
        return if (text.isBlank()) defaultPath else text
    }
}
