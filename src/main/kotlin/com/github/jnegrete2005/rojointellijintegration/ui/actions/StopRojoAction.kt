package com.github.jnegrete2005.rojointellijintegration.ui.actions

import com.github.jnegrete2005.rojointellijintegration.core.RojoServerService
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.components.service

/**
 * Stops the currently running Rojo server for the active project.
 *
 * This action is intentionally small: it only delegates to the project-level
 * core service so it can be reused from menus, toolbar buttons, or shortcuts.
 */
class StopRojoAction : AnAction("Stop Rojo") {

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        project.service<RojoServerService>().stopRojoServe()
    }

    override fun update(e: AnActionEvent) {
        // Keep the action visible only when there is an active project context.
        e.presentation.isEnabledAndVisible = e.project != null
    }
}
