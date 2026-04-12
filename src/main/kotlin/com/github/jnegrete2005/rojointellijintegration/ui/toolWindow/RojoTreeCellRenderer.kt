package com.github.jnegrete2005.rojointellijintegration.ui.toolWindow

import com.github.jnegrete2005.rojointellijintegration.core.RojoNode
import com.intellij.icons.AllIcons
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import javax.swing.JTree
import javax.swing.tree.DefaultMutableTreeNode

class RojoTreeCellRenderer : ColoredTreeCellRenderer() {
    override fun customizeCellRenderer(
        tree: JTree, value: Any?, selected: Boolean, expanded: Boolean, leaf: Boolean, row: Int, hasFocus: Boolean
    ) {
        val node = value as? DefaultMutableTreeNode ?: return
        val rojoNode = node.userObject as? RojoNode ?: return

        icon = when (rojoNode.className) {

            // Un icono de consola o archivo de texto para los Scripts normales
            "ServerScriptService" -> AllIcons.Nodes.Console

            // Un icono distinto para scripts de cliente (front-end)
            "LocalScript" -> AllIcons.Nodes.WebFolder

            // Un icono de "Librería" o clase para los Modules
            "ModuleScript" -> AllIcons.Nodes.Library

            // Carpetas normales
            "Folder" -> AllIcons.Nodes.Console

            // Un engranaje para servicios (Workspace, ReplicatedStorage, etc.)
            "DataModel", "Workspace", "ReplicatedStorage", "ServerScriptService", "ServerStorage", "StarterPlayer" -> AllIcons.General.GearPlain

            // Un cubo o paquete para piezas físicas
            "Part", "MeshPart", "SpawnLocation" -> AllIcons.Nodes.Artifact

            // Un icono de pantalla para las interfaces
            // Pon esta en su lugar:
            "ScreenGui", "Frame", "TextLabel", "TextButton" -> AllIcons.FileTypes.UiForm

            // Por defecto: Si no sabemos qué es, pero tiene hijos, es carpeta. Si no, desconocido.
            else -> if (leaf) AllIcons.Nodes.Unknown else AllIcons.Nodes.Folder
        }

        // Formato del Texto
        append(rojoNode.name, SimpleTextAttributes.REGULAR_ATTRIBUTES)

        if (rojoNode.className != null) {
            append(" [${rojoNode.className}]", SimpleTextAttributes.GRAY_ATTRIBUTES)
        }
        if (rojoNode.path != null) {
            append(" -> ${rojoNode.path}", SimpleTextAttributes.GRAY_ITALIC_ATTRIBUTES)
        }
    }
}