package com.github.jnegrete2005.rojointellijintegration.editor.schema

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VfsUtil
import com.jetbrains.jsonSchema.extension.JsonSchemaFileProvider
import com.jetbrains.jsonSchema.extension.SchemaType

class RojoJsonSchemaFileProvider : JsonSchemaFileProvider {

    // Nombre que aparecerá en la interfaz del IDE (abajo a la derecha)
    override fun getName(): String = "Rojo Project"

    // Solo se activa en archivos de configuración de Rojo
    override fun isAvailable(file: VirtualFile): Boolean {
        val isProjectJson = file.name.endsWith(".project.json")
        // ESTO TE DIRÁ SI EL IDE ESTÁ LEYENDO EL ARCHIVO
        println("Rojo Plugin -> Revisando archivo: ${file.name} | ¿Es válido?: $isProjectJson")
        return isProjectJson
    }

    override fun getSchemaFile(): VirtualFile? {
        val resourceUrl = javaClass.getResource("/schema/rojo-schema.json")
        // ESTO TE DIRÁ SI ENCUENTRA EL JSON O SI LA RUTA ESTÁ MAL
        println("Rojo Plugin -> Buscando esquema JSON. URL encontrada: $resourceUrl")

        return if (resourceUrl != null) VfsUtil.findFileByURL(resourceUrl) else null
    }

    // Le indica a JetBrains cómo debe tratar este esquema
    override fun getSchemaType(): SchemaType = SchemaType.embeddedSchema
}