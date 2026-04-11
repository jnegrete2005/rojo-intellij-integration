package org.jetbrains.plugins.template.run

import com.intellij.openapi.options.SettingsEditor
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel

/**
 * Stub settings editor for [RojoRunConfiguration].
 *
 * This editor is displayed in the *Run/Debug Configurations* dialog when a
 * user selects a Rojo configuration.  A proper settings UI (custom rojo
 * executable path, project file override, etc.) will be implemented in a
 * follow-up PR.
 */
class RojoRunConfigurationEditor : SettingsEditor<RojoRunConfiguration>() {

    private val panel = JPanel().apply {
        add(JLabel("Rojo run configuration settings will appear here in a future update."))
    }

    override fun createEditor(): JComponent = panel

    /** Populates the editor fields from the given [configuration]. */
    override fun resetEditorFrom(configuration: RojoRunConfiguration) {
        // No persisted settings to restore yet.
    }

    /** Writes the current editor state back into [configuration]. */
    override fun applyEditorTo(configuration: RojoRunConfiguration) {
        // No settings to apply yet.
    }
}
