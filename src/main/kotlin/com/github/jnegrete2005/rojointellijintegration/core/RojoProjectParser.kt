package com.github.jnegrete2005.rojointellijintegration.core

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.intellij.openapi.project.Project
import java.io.File

class RojoProjectParser {
    // Guardamos la ruta base del proyecto para saber dónde buscar las carpetas físicas
    private var projectBasePath: String = ""

    fun parseProjectFile(project: Project): RojoNode? {
        val basePath = project.basePath ?: return null
        this.projectBasePath = basePath

        val file = File(basePath, "default.project.json")

        if (!file.exists()) return null

        return try {
            val jsonString = file.readText(Charsets.UTF_8)
            val jsonObject = JsonParser.parseString(jsonString).asJsonObject

            if (jsonObject.has("tree")) {
                val treeObj = jsonObject.getAsJsonObject("tree")
                val projectName = jsonObject.get("name")?.asString ?: project.name

                parseNode(projectName, treeObj)
            } else {
                null
            }
        } catch (e: Exception) {
            println("Error al parsear el JSON de Rojo: ${e.message}")
            null
        }
    }

    private fun parseNode(nodeName: String, jsonObject: JsonObject): RojoNode {
        val className = jsonObject.get("\$className")?.asString
        val path = jsonObject.get("\$path")?.asString

        val node = RojoNode(name = nodeName, className = className, path = path)

        // 1. Añadimos los hijos que estén escritos explícitamente en el JSON
        for ((key, value) in jsonObject.entrySet()) {
            if (!key.startsWith("\$") && value.isJsonObject) {
                val childNode = parseNode(key, value.asJsonObject)
                node.children.add(childNode)
            }
        }

        // 2. ¡LA MAGIA NUEVA! Si hay un $path, vamos a leer el disco duro físicamente
        if (path != null) {
            val physicalFile = File(projectBasePath, path)
            // Verificamos que la carpeta exista realmente en tu IntelliJ
            if (physicalFile.exists() && physicalFile.isDirectory) {
                scanPhysicalDirectory(physicalFile, node.children)
            }
        }

        return node
    }

    // Función recursiva que lee archivos de Windows/Mac y los convierte en nodos de Roblox
    private fun scanPhysicalDirectory(directory: File, childrenList: MutableList<RojoNode>) {
        val files = directory.listFiles() ?: return

        // Ordenamos alfabéticamente (primero carpetas, luego archivos) para que se vea bonito
        val sortedFiles = files.sortedWith(compareBy({ !it.isDirectory }, { it.name }))

        for (file in sortedFiles) {
            val name = file.name

            if (file.isDirectory) {
                // Ignoramos carpetas ocultas o de sistema (como .idea o .git)
                if (name.startsWith(".")) continue

                // Creamos un nodo carpeta y volvemos a escanear por si hay cosas dentro
                val dirNode = RojoNode(name = name, className = "Folder", path = null)
                scanPhysicalDirectory(file, dirNode.children)
                childrenList.add(dirNode)

            } else {
                // Solo nos interesan los archivos de código Lua
                if (name.endsWith(".luau") || name.endsWith(".lua")) {

                    // Rojo ignora los archivos "init" como hijos porque los fusiona con la carpeta padre
                    if (name.startsWith("init.")) continue

                    // Adivinamos la clase del script según cómo se llame el archivo
                    val inferredClass = when {
                        name.endsWith(".server.luau") || name.endsWith(".server.lua") -> "Script"
                        name.endsWith(".client.luau") || name.endsWith(".client.lua") -> "LocalScript"
                        else -> "ModuleScript"
                    }

                    // Limpiamos el nombre (ej: "Parkour.client.luau" -> "Parkour")
                    val cleanName = name.substringBefore(".server").substringBefore(".client").substringBefore(".lua")

                    val fileNode = RojoNode(name = cleanName, className = inferredClass, path = null)
                    childrenList.add(fileNode)
                }
            }
        }
    }
}