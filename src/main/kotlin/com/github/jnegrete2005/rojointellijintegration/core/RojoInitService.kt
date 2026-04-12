package com.github.jnegrete2005.rojointellijintegration.core

import com.intellij.execution.configurations.PathEnvironmentVariableUtil
import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import java.io.File

@Service(Service.Level.PROJECT)
class RojoInitService(private val project: Project) {

    fun hasRojoExecutable(): Boolean {
        val executable = ExecutableService.getResolvedExecutablePath()
        val executablePath = RojoDownloadService.getResolvedExecutablePath()

        if (executablePath == "rojo") {
            val fileInPath = PathEnvironmentVariableUtil.findInPath("rojo")
            return fileInPath != null && fileInPath.canExecute()
        }

        val file = File(executablePath)
        return file.exists() && file.canExecute()
    }

    fun isProjectInitialized(): Boolean {
        val basePath = project.basePath ?: return false
        val configFile = File(basePath, "default.project.json")
        return configFile.exists()
    }

    fun runRojoInit(): Result<Unit> {
        if (project.basePath == null) {
            return Result.failure(IllegalStateException("Could not determine the project path."))
            //consoleView.print("Error: \n", ConsoleViewContentType.ERROR_OUTPUT)
        }

        return runCatching {
            val templateService = project.getService(RojoTemplateService::class.java)
            templateService.applyTemplate("rojo-basic", null)
        }
        //consoleView.print("Revisando e inicializando estructura de Rojo...\n", ConsoleViewContentType.SYSTEM_OUTPUT)
    }
}