package com.github.jnegrete2005.rojointellijintegration.core

import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import java.io.File

@Service(Service.Level.PROJECT)
class RojoInitService(private val project: Project) {

    fun runRojoInit(consoleView: ConsoleView) {
        val basePath = project.basePath

        if (basePath == null) {
            consoleView.print("Error: Could not determine the project path.\n", ConsoleViewContentType.ERROR_OUTPUT)
            return
        }

        val configFile = File(basePath, "default.project.json")

        if (configFile.exists()) {
            consoleView.print("Skipping init: Rojo project already initialized.\n", ConsoleViewContentType.SYSTEM_OUTPUT)
        } else {
            consoleView.print("Initializing new Rojo project...\n", ConsoleViewContentType.SYSTEM_OUTPUT)
            
            // Reaches over to the ServerService engine to execute the CLI command
            project.getService(RojoServerService::class.java).executeRojoCommand(consoleView, "init")
        }
    }
}
