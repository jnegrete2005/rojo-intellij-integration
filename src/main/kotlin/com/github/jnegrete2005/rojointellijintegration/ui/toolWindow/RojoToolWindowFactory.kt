package com.github.jnegrete2005.rojointellijintegration.ui.toolWindow

import com.github.jnegrete2005.rojointellijintegration.core.RojoDownloadService
import com.github.jnegrete2005.rojointellijintegration.core.RojoInitService
import com.intellij.execution.filters.TextConsoleBuilderFactory
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.components.JBLabel
import com.intellij.ui.content.ContentFactory
import com.github.jnegrete2005.rojointellijintegration.core.RojoServerService
import com.github.jnegrete2005.rojointellijintegration.ui.utils.RojoNotifier
import com.intellij.icons.AllIcons
import com.intellij.ui.SimpleColoredComponent
import com.intellij.ui.SimpleTextAttributes
import com.jetbrains.rhizomedb.IndexQuery
import java.awt.BorderLayout
import java.awt.Component
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.Timer
import java.awt.FlowLayout
import javax.swing.Box
import kotlin.jvm.java


/**
 * Main Rojo UI entrypoint shown as a Tool Window.
 *
 * This class only orchestrates UI behavior (buttons/status/prompt/notifications)
 * and delegates process/download logic to core services.
 */
class RojoToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        // Project services from the core layer.
        val serverService = project.service<RojoServerService>()
        val initService = project.service<RojoInitService>()
        val downloadManager = project.service<RojoDownloadService>()

        // Shared console used to display stdout/stderr from Rojo commands.
        val consoleView = TextConsoleBuilderFactory.getInstance()
            .createBuilder(project)
            .console

        val statusLabel = SimpleColoredComponent().apply {
            alignmentX = Component.CENTER_ALIGNMENT
        }

        fun createUniformButton(text: String): JButton {
            return JButton(text).apply {
                alignmentX = Component.CENTER_ALIGNMENT
                preferredSize = java.awt.Dimension(200, 32)
                maximumSize = java.awt.Dimension(200, 32)
                minimumSize = java.awt.Dimension(200, 32)            }
        }

        val installButton = createUniformButton("Install Rojo")
        val initButton = createUniformButton("Initialize Project")
        val startButton = createUniformButton("Start Server")
        val stopButton = createUniformButton("Stop Server")

        fun refreshUiState() {
            // Pull current state from services and mirror it in the UI.
            val installed = initService.hasRojoExecutable()
            val initialized = initService.isProjectInitialized()
            val running = serverService.isRunning()

            // Before refreshing state, clear component to avoid repeated texts
            statusLabel.clear()

            when {
                !installed -> {
                    statusLabel.icon = AllIcons.General.Error
                    statusLabel.append("Rojo not installed", SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
                }
                running -> {
                    statusLabel.icon = AllIcons.Actions.Execute
                    statusLabel.append("Rojo running", SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
                }
                initialized -> {
                    statusLabel.icon = AllIcons.General.Information
                    statusLabel.append("Rojo ready to run", SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
                }
                else -> {
                    statusLabel.icon = AllIcons.General.InspectionsOK
                    statusLabel.append("Rojo installed. Ready to init project", SimpleTextAttributes.REGULAR_BOLD_ATTRIBUTES)
                }
            }

            //statusLabel.text = "Rojo installed: $installed | Initialized: $initialized | Running: $running"

            // Enable/disable actions based on current state to avoid invalid flows.
            installButton.isEnabled = !installed
            initButton.text = if (initialized) "Init / Repair Project" else ("Initialize Project")
            startButton.isEnabled = installed && !running && initialized
            stopButton.isEnabled = running
        }

        // Keep the status label and button state in sync while background tasks run.
        val autoRefreshTimer = Timer(1500) { refreshUiState() }

        fun ensureInstalledWithPrompt(): Boolean {
            if (initService.hasRojoExecutable()) return true

            // Ask for explicit consent before starting background installation.
            val result = Messages.showYesNoDialog(
                project,
                "Rojo is not installed. Do you want to install it now?",
                "Install Rojo",
                "Install",
                "Cancel",
                Messages.getQuestionIcon()
            )

            if (result != Messages.YES) {
                RojoNotifier.info(project, "Install Rojo", "Installation cancelled by user.")
                return false
            }

            // installRojo runs in background; caller must try the action again later.
            downloadManager.installRojo(consoleView)
            RojoNotifier.info(project, "Install Rojo", "Installation started. Try again when it finishes.")
            refreshUiState()
            return false
        }


        // Install button explicitly starts background installer.
        installButton.alignmentX = Component.CENTER_ALIGNMENT
        installButton.addActionListener {
            downloadManager.installRojo(consoleView)
            RojoNotifier.info(project, "Install Rojo", "Installation started.")
            refreshUiState()
        }

        // Initialize project only when installation check passes.
        initButton.alignmentX = Component.CENTER_ALIGNMENT
        initButton.addActionListener {
            if (!ensureInstalledWithPrompt()) return@addActionListener
            initService.runRojoInit(consoleView)
            refreshUiState()
        }

        // Start/stop server controls Rojo sync process lifecycle.
        startButton.alignmentX = Component.CENTER_ALIGNMENT
        startButton.addActionListener {
            if (!ensureInstalledWithPrompt()) return@addActionListener
            serverService.startRojoServe(consoleView)
            refreshUiState()
        }

        stopButton.alignmentX = Component.CENTER_ALIGNMENT
        stopButton.addActionListener {
            serverService.stopRojoServe()
            refreshUiState()
        }

        val statusWrapper = JPanel(FlowLayout(FlowLayout.CENTER, 0, 0)).apply {
            isOpaque = false
            add(statusLabel)
        }

        val buttonPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(statusWrapper)
            add(Box.createVerticalStrut(10)) // Space between status and first button
            add(installButton)
            add(Box.createVerticalStrut(6))  // Space between buttons
            add(initButton)
            add(Box.createVerticalStrut(6))
            add(startButton)
            add(Box.createVerticalStrut(6))
            add(stopButton)
        }

        // Wrapper que centra horizontalmente todo el bloque de botones
        val topCenteredPanel = JPanel(FlowLayout(FlowLayout.CENTER, 0, 8)).apply {
            add(buttonPanel)
        }

        val mainPanel = JPanel(BorderLayout()).apply {
            add(topCenteredPanel, BorderLayout.NORTH)
            add(consoleView.component, BorderLayout.CENTER)
        }

        // Polling refresh keeps status in sync while background tasks/processes run.
        refreshUiState()
        autoRefreshTimer.start()

        val content = ContentFactory.getInstance().createContent(mainPanel, null, false)
        // Stop timer when content is disposed to avoid leaks.
        content.setDisposer { autoRefreshTimer.stop() }
        toolWindow.contentManager.addContent(content)
    }

    override fun shouldBeAvailable(project: Project): Boolean = true
}
