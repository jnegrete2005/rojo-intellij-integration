package org.jetbrains.plugins.template.toolWindow

import com.intellij.execution.filters.TextConsoleBuilderFactory
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory
import org.jetbrains.plugins.template.services.RojoProcessManager
import java.awt.BorderLayout
import java.awt.Component
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JPanel

/**
 * Factory that creates the Rojo tool window docked to the right side of the IDE.
 *
 * The tool window contains three action buttons:
 *  - **Initialize Project** — runs `rojo init` in the project's root directory.
 *  - **Start Server**       — runs `rojo serve` in the project's root directory.
 *  - **Stop Server**        — terminates the running `rojo serve` process.
 *
 * All process output is displayed in an embedded [ConsoleView] below the buttons.
 */
class RojoToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val processManager = project.service<RojoProcessManager>()

        // Shared console view that receives stdout/stderr from every rojo process.
        val consoleView = TextConsoleBuilderFactory.getInstance()
            .createBuilder(project)
            .console

        // --- Button panel (top section) ---
        val buttonPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)

            // Downloads, verifies, and installs the rojo binary to /usr/local/bin.
            add(JButton("Install Rojo").apply {
                alignmentX = Component.CENTER_ALIGNMENT
                addActionListener { processManager.installRojo(consoleView) }
            })

            // Runs `rojo init` to scaffold a new Rojo project.
            add(JButton("Initialize Project").apply {
                alignmentX = Component.CENTER_ALIGNMENT
                addActionListener { processManager.runRojoInit(consoleView) }
            })

            // Runs `rojo serve` so that Roblox Studio can sync file changes.
            add(JButton("Start Server").apply {
                alignmentX = Component.CENTER_ALIGNMENT
                addActionListener { processManager.startRojoServe(consoleView) }
            })

            // Terminates the running `rojo serve` process.
            add(JButton("Stop Server").apply {
                alignmentX = Component.CENTER_ALIGNMENT
                addActionListener { processManager.stopRojoServe() }
            })
        }

        // --- Main panel: buttons at the top, console view fills the rest ---
        val mainPanel = JPanel(BorderLayout()).apply {
            add(buttonPanel, BorderLayout.NORTH)
            add(consoleView.component, BorderLayout.CENTER)
        }

        val content = ContentFactory.getInstance().createContent(mainPanel, null, false)
        toolWindow.contentManager.addContent(content)
    }

    override fun shouldBeAvailable(project: Project) = true
}
