package org.jetbrains.plugins.template.services

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.OSProcessHandler
import com.intellij.execution.process.ProcessTerminatedListener
import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Project-level service responsible for executing Rojo CLI commands.
 *
 * Uses [GeneralCommandLine] and [OSProcessHandler] to launch rojo processes in
 * the background.  All stdout and stderr output is routed to a caller-supplied
 * [ConsoleView] so the user can follow progress directly in the tool window.
 *
 * **Executable path**: [ROJO_EXECUTABLE] is currently a placeholder string.
 * Dynamic resolution (e.g. PATH look-up, user preferences) will be implemented
 * in a future update.
 *
 * **Linux / Pop_OS! compatibility**: Before launching a process the service
 * checks whether the resolved binary has the executable permission bit set and
 * fixes it automatically when it does not — a common issue when rojo is
 * distributed as a downloaded binary rather than installed via a package manager.
 */
@Service(Service.Level.PROJECT)
class RojoProcessManager(private val project: Project) {

    companion object {
        /**
         * Placeholder path for the rojo binary.
         *
         * When the value is a bare name (no path separator), the OS will resolve
         * it through the PATH environment variable — which is the desired
         * behaviour when rojo is installed system-wide.  Replace this constant
         * (or add a settings UI) to support custom installation locations.
         */
        private const val ROJO_EXECUTABLE = "rojo"
    }

    /** Handle for the currently running `rojo serve` process, if any. */
    private var serveProcessHandler: OSProcessHandler? = null

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Executes `rojo init` in the project root.
     *
     * @param consoleView receives all process output.
     */
    fun runRojoInit(consoleView: ConsoleView) {
        executeRojoCommand(consoleView, "init")
    }

    /**
     * Starts `rojo serve` in the project root.
     *
     * If a `rojo serve` process is already running it is stopped first so only
     * one server instance is active at a time.
     *
     * @param consoleView receives all process output.
     */
    fun startRojoServe(consoleView: ConsoleView) {
        stopRojoServe()
        serveProcessHandler = executeRojoCommand(consoleView, "serve")
    }

    /**
     * Gracefully terminates the running `rojo serve` process.
     *
     * This is a no-op when no server process is active.
     */
    fun stopRojoServe() {
        serveProcessHandler?.let { handler ->
            if (!handler.isProcessTerminated) {
                handler.destroyProcess()
                thisLogger().info("RojoProcessManager: rojo serve process terminated.")
            }
        }
        serveProcessHandler = null
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /**
     * Builds a [GeneralCommandLine] for the given [args], ensures the binary is
     * executable (Linux / Pop_OS! fix), launches an [OSProcessHandler], and
     * pipes all output to [consoleView].
     *
     * @param consoleView receives stdout and stderr output.
     * @param args        CLI arguments appended after the executable, e.g. `"init"` or `"serve"`.
     * @return the started [OSProcessHandler], or `null` if the process could not be launched.
     */
    private fun executeRojoCommand(consoleView: ConsoleView, vararg args: String): OSProcessHandler? {
        val workingDir = project.basePath?.let { File(it) } ?: run {
            consoleView.print(
                "Rojo: Error — could not determine project base directory.\n",
                ConsoleViewContentType.ERROR_OUTPUT
            )
            return null
        }

        return try {
            val commandLine = GeneralCommandLine(ROJO_EXECUTABLE, *args)
                .withWorkDirectory(workingDir)
                .withCharset(StandardCharsets.UTF_8)

            // Ensure the binary has the executable permission on Linux/Unix.
            ensureExecutable(commandLine.exePath, consoleView)

            val handler = OSProcessHandler(commandLine)
            // Appends "[Process finished with exit code N]" to the console automatically.
            ProcessTerminatedListener.attach(handler)
            // Route all process stdout/stderr to the shared console view.
            consoleView.attachToProcess(handler)
            handler.startNotify()

            thisLogger().info("RojoProcessManager: started rojo ${args.joinToString(" ")}")
            handler
        } catch (e: ExecutionException) {
            val message = "Rojo: Failed to run 'rojo ${args.joinToString(" ")}': ${e.message}\n"
            consoleView.print(message, ConsoleViewContentType.ERROR_OUTPUT)
            thisLogger().warn(message, e)
            null
        }
    }

    /**
     * Sets the executable permission bit on [executablePath] when it points to
     * an existing file that is not yet executable.
     *
     * This is a no-op on Windows and when [executablePath] is a bare command
     * name (i.e. resolved through PATH at runtime).
     *
     * @param executablePath absolute or relative path to the rojo binary.
     * @param consoleView    optional console view for diagnostic messages.
     */
    private fun ensureExecutable(executablePath: String, consoleView: ConsoleView? = null) {
        // Skip on Windows — permission bits are not applicable.
        if (System.getProperty("os.name", "").lowercase().contains("win")) return

        val file = File(executablePath)
        if (file.exists() && !file.canExecute()) {
            // Grant execute permission to all users (owner, group, others) so the
            // binary is runnable regardless of which user account launched the IDE.
            if (file.setExecutable(true, /* ownerOnly = */ false)) {
                thisLogger().info("RojoProcessManager: set +x on '$executablePath'")
            } else {
                val warning = "Rojo: Warning — could not set executable permission on '$executablePath'.\n"
                consoleView?.print(warning, ConsoleViewContentType.SYSTEM_OUTPUT)
                thisLogger().warn(warning)
            }
        }
    }
}
