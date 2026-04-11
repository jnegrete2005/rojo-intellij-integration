package org.jetbrains.plugins.template.run

import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.execution.configurations.ConfigurationType
import com.intellij.execution.configurations.RunConfiguration
import com.intellij.openapi.project.Project

/**
 * Factory that produces [RojoRunConfiguration] instances for the
 * [RojoRunConfigurationType].
 *
 * IntelliJ Platform calls [createTemplateConfiguration] when a user adds a
 * new Rojo run configuration from the *Run/Debug Configurations* dialog.
 */
class RojoRunConfigurationFactory(type: ConfigurationType) : ConfigurationFactory(type) {

    override fun getId(): String = ID

    override fun createTemplateConfiguration(project: Project): RunConfiguration =
        RojoRunConfiguration(project, this, "Rojo Serve")

    companion object {
        const val ID = "RojoRunConfigurationFactory"
    }
}
