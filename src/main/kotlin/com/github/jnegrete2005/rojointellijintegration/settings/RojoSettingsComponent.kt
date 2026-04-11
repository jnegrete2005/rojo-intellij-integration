package com.github.jnegrete2005.rojointellijintegration.settings

import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.Cell
import com.intellij.ui.dsl.builder.panel
import javax.swing.JPanel

class RojoSettingsComponent {

    val panel: JPanel
    private lateinit var autoDownloadCheckbox: Cell<JBCheckBox>
    private lateinit var customPathField: Cell<TextFieldWithBrowseButton>

    init {
        panel = panel {
            row {
                autoDownloadCheckbox = checkBox("Descargar y gestionar Rojo automáticamente")
            }
            row("Ruta del ejecutable:") {
                // Solo archivos (el primer true), no carpetas, no jars...
                val descriptor = FileChooserDescriptor(true, false, false, false, false, false)
                    .withTitle("Seleccionar Ejecutable de Rojo")

                customPathField = textFieldWithBrowseButton(descriptor, null)
            }
        }

        // Listener para que el cambio sea instantáneo al hacer clic
        autoDownloadCheckbox.component.addActionListener {
            updateUIState()
        }
    }

    // Esta función es la que "descongela" el campo
    private fun updateUIState() {
        val isAuto = autoDownloadCheckbox.component.isSelected
        // Si es automático (true), el campo se deshabilita (false)
        customPathField.component.isEnabled = !isAuto
        // También deshabilitamos el botón de los tres puntitos del buscador
        customPathField.component.button.isEnabled = !isAuto
    }

    var useAutoDownload: Boolean
        get() = autoDownloadCheckbox.component.isSelected
        set(value) {
            autoDownloadCheckbox.component.isSelected = value
            updateUIState() // Actualizamos al cargar
        }

    var customExecutablePath: String
        get() = customPathField.component.text
        set(value) { customPathField.component.text = value }
}