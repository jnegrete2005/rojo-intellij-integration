package org.jetbrains.plugins.template.run

import com.intellij.execution.configurations.ConfigurationTypeBase
import com.intellij.icons.AllIcons

/**
 * Declares the "Rojo" run configuration type that appears in the
 * *Run/Debug Configurations* dialog under its own category.
 *
 * Registering a [com.intellij.execution.configurations.ConfigurationType] here
 * allows users to create named configurations that run `rojo serve` using the
 * standard IDE green "Play" button.
 */
class RojoRunConfigurationType : ConfigurationTypeBase(
    /* id          */ ID,
    /* displayName */ "Rojo",
    /* description */ "Runs the Rojo sync server (rojo serve) for a Roblox project.",
    /* icon        */ AllIcons.RunConfigurations.Application
) {
    companion object {
        const val ID = "RojoRunConfiguration"
    }

    init {
        addFactory(RojoRunConfigurationFactory(this))
    }
}
