package com.github.jnegrete2005.rojointellijintegration.core

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.intellij.openapi.project.Project
import java.io.File

class RojoProjectParser {

    fun parseProjectFile(project: Project): RojoNode? {
        val basePath = project.basePath ?: return null
        val file = File(basePath, "default.project.json")

        // Si no hay JSON, no hay árbol
        if (!file.exists()) return null

        return try {
            val jsonString = file.readText(Charsets.UTF_8)
            val jsonObject = JsonParser.parseString(jsonString).asJsonObject

            // Buscamos la raíz principal del proyecto, que siempre se llama "tree"
            if (jsonObject.has("tree")) {
                val treeObj = jsonObject.getAsJsonObject("tree")
                val projectName = jsonObject.get("name")?.asString ?: project.name

                // Empezamos a construir el árbol desde la raíz
                parseNode(projectName, treeObj)
            } else {
                null
            }
        } catch (e: Exception) {
            println("Error al parsear el JSON de Rojo: ${e.message}")
            null
        }
    }

    // Esta función se llama a sí misma para entrar en las subcarpetas infinitamente
    private fun parseNode(nodeName: String, jsonObject: JsonObject): RojoNode {
        // Extraemos las propiedades especiales de Rojo (empiezan por $)
        val className = jsonObject.get("\$className")?.asString
        val path = jsonObject.get("\$path")?.asString

        val node = RojoNode(name = nodeName, className = className, path = path)

        // Ahora revisamos todo lo demás que haya dentro de este bloque
        for ((key, value) in jsonObject.entrySet()) {
            // Ignoramos las claves de sistema que empiezan por "$" (como $className o $properties)
            // Si el valor es un objeto (otra llave de JSON), significa que es un hijo
            if (!key.startsWith("\$") && value.isJsonObject) {
                // ¡Llamada recursiva! Parseamos el hijo y lo añadimos a la lista
                val childNode = parseNode(key, value.asJsonObject)
                node.children.add(childNode)
            }
        }

        return node
    }
}