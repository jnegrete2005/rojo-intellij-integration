package com.github.jnegrete2005.rojointellijintegration.ui.utils

import com.intellij.notification.NotificationType
import com.intellij.notification.Notifications
import com.intellij.notification.Notification
import com.intellij.openapi.project.Project

/**
 * Small notification facade used by UI components.
 *
 * Centralizing notifications here avoids repeating Notification API boilerplate
 * across tool window/actions/widgets.
 */
object RojoNotifier {
    private const val GROUP_ID = "Rojo Notifications"

    /** Use for normal lifecycle events (started/stopped/install started). */
    fun info(project: Project?, title: String, content: String) {
        notify(project, title, content, NotificationType.INFORMATION)
    }

    /** Use for recoverable situations that still need user attention. */
    fun warn(project: Project?, title: String, content: String) {
        notify(project, title, content, NotificationType.WARNING)
    }

    /** Use for failures that block the requested action. */
    fun error(project: Project?, title: String, content: String) {
        notify(project, title, content, NotificationType.ERROR)
    }

    // Single place that creates/dispatches JetBrains notifications.
    private fun notify(project: Project?, title: String, content: String, type: NotificationType) {
        val notification = Notification(GROUP_ID, title, content, type)
        Notifications.Bus.notify(notification, project)
    }
}
