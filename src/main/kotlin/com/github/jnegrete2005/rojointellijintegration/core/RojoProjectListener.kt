package com.github.jnegrete2005.rojointellijintegration.core

import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManagerListener

/**
 * Stops the Rojo server when the IDE project window is closed.
 *
 * Registered as an application-level listener in plugin.xml so it fires
 * automatically whenever any project managed by this plugin is closed
 * (e.g. the user clicks the window's 'x' button).
 */
class RojoProjectListener : ProjectManagerListener {
    override fun projectClosing(project: Project) {
        project.service<RojoServerService>().stopRojoServe()
    }
}
