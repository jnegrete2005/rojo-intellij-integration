package com.github.jnegrete2005.rojointellijintegration.core

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.OSProcessHandler
import com.intellij.execution.process.ProcessTerminatedListener
import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import java.io.File
import java.nio.charset.StandardCharsets

@Service(Service.Level.PROJECT)
class RojoServerService(private val project: Project) {

    private var serveProcessHandler: OSProcessHandler? = null

    fun startRojoServe(consoleView: ConsoleView): Boolean {
        stopRojoServe()
        val handler = executeRojoCommand(consoleView, "serve") ?: return false
        serveProcessHandler = handler
        return true
    }

    fun isRunning(): Boolean {
        return serveProcessHandler?.isProcessTerminated == false
    }

    fun stopRojoServe() {
        serveProcessHandler?.let { handler ->
            if (!handler.isProcessTerminated) {
                handler.destroyProcess()
                thisLogger().info("RojoServerService: rojo serve process terminated.")
            }
        }
        serveProcessHandler = null
    }

    /** Expose the executor so RojoInitService can use it to run short commands */
    fun executeRojoCommand(consoleView: ConsoleView, vararg args: String): OSProcessHandler? {
        val workingDir = project.basePath?.let { File(it) } ?: run {
            consoleView.print("Rojo: Error — could not determine project base directory.\n", ConsoleViewContentType.ERROR_OUTPUT)
            return null
        }

        return try {
            // Reaches over to the ExecutableService to grab the correct path (respects custom binary setting)
            val commandLine = GeneralCommandLine(project.service<ExecutableService>().getResolvedExecutablePath(), *args)
                .withWorkDirectory(workingDir)
                .withCharset(StandardCharsets.UTF_8)

            ensureExecutable(commandLine.exePath, consoleView)

            val handler = OSProcessHandler(commandLine)
            ProcessTerminatedListener.attach(handler)
            consoleView.attachToProcess(handler)
            handler.startNotify()

            thisLogger().info("RojoServerService: started rojo ${args.joinToString(" ")}")
            handler
        } catch (e: ExecutionException) {
            val message = "Rojo: Failed to run 'rojo ${args.joinToString(" ")}': ${e.message}\n"
            consoleView.print(message, ConsoleViewContentType.ERROR_OUTPUT)
            thisLogger().warn(message, e)
            null
        }
    }

    private fun ensureExecutable(executablePath: String, consoleView: ConsoleView? = null) {
        if (System.getProperty("os.name", "").lowercase().contains("win")) return
        val file = File(executablePath)
        if (file.exists() && !file.canExecute()) {
            if (file.setExecutable(true, false)) {
                thisLogger().info("RojoServerService: set +x on '$executablePath'")
            } else {
                val warning = "Rojo: Warning — could not set executable permission on '$executablePath'.\n"
                consoleView?.print(warning, ConsoleViewContentType.SYSTEM_OUTPUT)
                thisLogger().warn(warning)
            }
        }
    }
}