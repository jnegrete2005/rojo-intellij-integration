package com.github.jnegrete2005.rojointellijintegration.editor.schema

import com.intellij.openapi.project.Project
import com.jetbrains.jsonSchema.extension.JsonSchemaFileProvider
import com.jetbrains.jsonSchema.extension.JsonSchemaProviderFactory

class RojoJsonSchemaProviderFactory : JsonSchemaProviderFactory {

    // Devuelve una lista que contiene nuestro proveedor de Rojo
    override fun getProviders(project: Project): List<JsonSchemaFileProvider> {
        return listOf(RojoJsonSchemaFileProvider())
    }
}