package org.jetbrains.plugins.template.run

import com.intellij.execution.ExecutionException
import com.intellij.execution.Executor
import com.intellij.execution.configurations.ConfigurationFactory
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.configurations.RunConfigurationBase
import com.intellij.execution.configurations.RunConfigurationOptions
import com.intellij.execution.configurations.RunProfileState
import com.intellij.execution.process.OSProcessHandler
import com.intellij.execution.process.ProcessTerminatedListener
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Run configuration that executes `rojo serve` via the IDE's standard
 * Run/Debug infrastructure (the green "Play" button).
 *
 * **Executable path**: [ROJO_EXECUTABLE] is a placeholder.  Dynamic path
 * resolution (PATH look-up, user preferences) will be added in a future update.
 *
 * This is a minimal stub; settings persistence and a richer editor UI will be
 * built on top of this foundation in subsequent iterations.
 */
class RojoRunConfiguration(
    project: Project,
    factory: ConfigurationFactory,
    name: String
) : RunConfigurationBase<RunConfigurationOptions>(project, factory, name) {

    companion object {
        /**
         * Placeholder path for the rojo binary.
         *
         * A bare name causes the OS to resolve it through the PATH environment
         * variable — the desired behaviour for a system-wide installation.
         */
        private const val ROJO_EXECUTABLE = "rojo"
    }

    // -------------------------------------------------------------------------
    // RunConfiguration overrides
    // -------------------------------------------------------------------------

    override fun getConfigurationEditor(): SettingsEditor<out RojoRunConfiguration> =
        RojoRunConfigurationEditor()

    /**
     * Returns a [RunProfileState] that will launch `rojo serve` when the user
     * presses the "Play" button.
     */
    override fun getState(executor: Executor, environment: ExecutionEnvironment): RunProfileState =
        RojoCommandLineState(environment)

    /** No additional validation is required for this stub configuration. */
    override fun checkConfiguration() = Unit

    // -------------------------------------------------------------------------
    // Inner CommandLineState
    // -------------------------------------------------------------------------

    /**
     * Builds the [GeneralCommandLine] for `rojo serve` and wraps it in an
     * [OSProcessHandler] that IntelliJ Platform can manage through the
     * standard Run tool window.
     */
    private inner class RojoCommandLineState(environment: ExecutionEnvironment) :
        com.intellij.execution.configurations.CommandLineState(environment) {

        override fun startProcess(): OSProcessHandler {
            val workingDir = project.basePath?.let { File(it) }
                ?: throw ExecutionException("Rojo: Could not determine project base directory.")

            val commandLine = GeneralCommandLine(ROJO_EXECUTABLE, "serve")
                .withWorkDirectory(workingDir)
                .withCharset(StandardCharsets.UTF_8)

            val handler = OSProcessHandler(commandLine)
            // Appends "[Process finished with exit code N]" to the Run console.
            ProcessTerminatedListener.attach(handler)
            return handler
        }
    }
}
