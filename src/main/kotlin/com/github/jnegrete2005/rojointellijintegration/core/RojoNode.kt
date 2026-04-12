package com.github.jnegrete2005.rojointellijintegration.core

// Esta clase representa un elemento dentro de tu default.project.json
data class RojoNode(
    val name: String,                     // El nombre en el árbol (ej: "ReplicatedStorage")
    val className: String? = null,        // El tipo de instancia en Roblox (ej: "Folder", "Service")
    val path: String? = null,             // La ruta física en tu disco duro (ej: "src/shared")
    val children: MutableList<RojoNode> = mutableListOf() // Lo que hay dentro de esta carpeta
) {
    // Una pequeña función extra para saber si este nodo enlaza a un archivo físico
    fun hasPhysicalPath(): Boolean = path != null
}