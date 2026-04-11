package com.github.jnegrete2005.rojointellijintegration.core

import com.intellij.execution.configurations.PathEnvironmentVariableUtil
import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import java.io.File

@Service(Service.Level.PROJECT)
class RojoInitService(private val project: Project) {

    fun hasRojoExecutable(): Boolean {
        val executablePath = RojoDownloadService.getResolvedExecutablePath()

        // If the path is exactly "rojo", it means our custom install wasn't found,
        // so we need to check if the user actually has it installed globally in their system PATH.
        if (executablePath == "rojo") {
            val fileInPath = PathEnvironmentVariableUtil.findInPath("rojo")
            return fileInPath != null && fileInPath.canExecute()
        }

        // If it's a full custom path (e.g., ~/.local/bin/rojo), verify the file exists and is executable.
        val file = File(executablePath)
        return file.exists() && file.canExecute()
    }

    fun isProjectInitialized(): Boolean {
        val basePath = project.basePath ?: return false
        val configFile = File(basePath, "default.project.json")
        return configFile.exists()
    }

    fun runRojoInit(consoleView: ConsoleView) {
        val basePath = project.basePath

        if (basePath == null) {
            consoleView.print("Error: Could not determine the project path.\n", ConsoleViewContentType.ERROR_OUTPUT)
            return
        }

        if (isProjectInitialized()) {
            consoleView.print("Skipping init: Rojo project already initialized.\n", ConsoleViewContentType.SYSTEM_OUTPUT)
        } else {
            consoleView.print("Initializing new Rojo project...\n", ConsoleViewContentType.SYSTEM_OUTPUT)

            val configFile = File(basePath, "default.project.json")

            // 1. Escribimos la plantilla manualmente para evitar el error de Rojo
            createDefaultProjectJson(configFile, project.name)

            // 2. Creamos las carpetas físicas para que el "serve" no falle
            createDefaultFolders(basePath, consoleView)
        }
    }

    // --- Funciones Auxiliares ---

    private fun createDefaultProjectJson(file: File, projectName: String) {
        // Plantilla exacta de Rojo, inyectando el nombre real del proyecto
        val defaultJson = """
            {
              "name": "$projectName",
              "tree": {
                "${'$'}className": "DataModel",
                "ReplicatedStorage": {
                  "Shared": {
                    "${'$'}path": "src/shared"
                  }
                },
                "ServerScriptService": {
                  "Server": {
                    "${'$'}path": "src/server"
                  }
                },
                "StarterPlayer": {
                  "StarterPlayerScripts": {
                    "Client": {
                      "${'$'}path": "src/client"
                    }
                  }
                }
              }
            }
        """.trimIndent()

        file.writeText(defaultJson)
    }

    private fun createDefaultFolders(basePath: String, consoleView: ConsoleView) {
        val foldersToCreate = listOf("src/client", "src/server", "src/shared")
        var createdAny = false

        for (folderPath in foldersToCreate) {
            val folder = File(basePath, folderPath)
            // Crea la carpeta y cualquier carpeta padre (como src) si no existen
            if (!folder.exists()) {
                folder.mkdirs()
                createdAny = true
            }
        }

        if (createdAny) {
            consoleView.print("Rojo: Carpetas por defecto (src/client, src/server, src/shared) creadas con éxito.\n", ConsoleViewContentType.SYSTEM_OUTPUT)
        }

        // Refrescamos el explorador de archivos de IntelliJ para que el usuario vea los cambios sin tener que pulsar nada
        LocalFileSystem.getInstance().refreshWithoutFileWatcher(true)
    }
}