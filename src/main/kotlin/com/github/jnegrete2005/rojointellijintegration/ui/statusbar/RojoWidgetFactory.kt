package com.github.jnegrete2005.rojointellijintegration.ui.statusbar

import com.github.jnegrete2005.rojointellijintegration.core.RojoInitService
import com.github.jnegrete2005.rojointellijintegration.core.RojoServerService
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.CustomStatusBarWidget
import com.intellij.openapi.wm.StatusBar
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory
import com.intellij.ui.components.JBLabel
import javax.swing.JComponent
import javax.swing.Timer

/**
 * Factory responsible for creating the per-project Rojo status bar widget.
 *
 * This first version is intentionally minimal: it renders a text indicator and
 * keeps the implementation small while the rest of the UI module is completed.
 */
class RojoWidgetFactory : StatusBarWidgetFactory {

    companion object {
        const val WIDGET_ID = "RojoStatusWidget"
    }

    override fun getId(): String = WIDGET_ID

    override fun getDisplayName(): String = "Rojo"

    override fun isAvailable(project: Project): Boolean = true

    override fun createWidget(project: Project): StatusBarWidget = RojoStatusBarWidget(project)

    override fun disposeWidget(widget: StatusBarWidget) {
        widget.dispose()
    }

    override fun canBeEnabledOn(statusBar: StatusBar): Boolean = true

    private class RojoStatusBarWidget(private val project: Project) : CustomStatusBarWidget {
        private val initService = project.service<RojoInitService>()
        private val serverService = project.service<RojoServerService>()
        private val model = RojoWidget()
        private val label = JBLabel()
        private val refreshTimer = Timer(1500) { refreshStatus() }

        init {
            label.toolTipText = "Rojo status for project: ${project.name}"
            refreshStatus()
        }

        override fun ID(): String = WIDGET_ID

        override fun install(statusBar: StatusBar) {
            refreshTimer.start()
        }

        override fun dispose() {
            refreshTimer.stop()
        }

        override fun getComponent(): JComponent = label

        private fun refreshStatus() {
            val installed = initService.hasRojoExecutable()
            val running = serverService.isRunning()
            val message = when {
                running -> "Rojo: Running"
                installed -> "Rojo: Ready"
                else -> "Rojo: Not Installed"
            }

            model.setRuntimeStatus(installed = installed, running = running, message = message)
            label.text = model.getStatusText()
        }
    }
}
