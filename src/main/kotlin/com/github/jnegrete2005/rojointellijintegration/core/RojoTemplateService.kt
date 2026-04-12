package com.github.jnegrete2005.rojointellijintegration.core

import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import java.io.File
import java.util.zip.ZipInputStream

@Service(Service.Level.PROJECT)
class RojoTemplateService(private val project: Project) {

    fun applyTemplate(templateName: String, consoleView: ConsoleView) {
        val basePath = project.basePath ?: return

        // Busca el ZIP en tu carpeta resources/templates/
        val zipStream = this::class.java.getResourceAsStream("/templates/$templateName.zip")

        if (zipStream == null) {
            consoleView.print("Error interno: No se encontró la plantilla '$templateName.zip'.\n", ConsoleViewContentType.ERROR_OUTPUT)
            return
        }

        consoleView.print("Extrayendo plantilla '$templateName'...\n", ConsoleViewContentType.SYSTEM_OUTPUT)
        var filesExtracted = 0
        var filesSkipped = 0

        ZipInputStream(zipStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val destFile = File(basePath, entry.name)

                if (entry.isDirectory) {
                    destFile.mkdirs()
                } else {
                    destFile.parentFile?.mkdirs()

                    // Protegemos el código del usuario si el archivo ya existe
                    if (destFile.exists()) {
                        consoleView.print(" - Respetando archivo existente: ${entry.name}\n", ConsoleViewContentType.SYSTEM_OUTPUT)
                        filesSkipped++
                    } else {
                        val isTextFile = entry.name.endsWith(".json") || entry.name.endsWith(".luau") ||
                                entry.name.endsWith(".md") || entry.name.endsWith(".txt")

                        val fileBytes = zis.readBytes()

                        if (isTextFile) {
                            val content = String(fileBytes, Charsets.UTF_8)
                            val replacedContent = content.replace("{{PROJECT_NAME}}", project.name)
                            destFile.writeText(replacedContent, Charsets.UTF_8)
                        } else {
                            destFile.writeBytes(fileBytes)
                        }
                        filesExtracted++
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        consoleView.print("Plantilla aplicada: $filesExtracted creados, $filesSkipped omitidos.\n", ConsoleViewContentType.SYSTEM_OUTPUT)
        LocalFileSystem.getInstance().refreshWithoutFileWatcher(true)
    }
}