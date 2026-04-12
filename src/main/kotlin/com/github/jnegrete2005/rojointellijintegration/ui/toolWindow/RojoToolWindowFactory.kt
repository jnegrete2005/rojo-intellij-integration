package com.github.jnegrete2005.rojointellijintegration.ui.toolWindow

import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.github.jnegrete2005.rojointellijintegration.core.ExecutableService
import com.github.jnegrete2005.rojointellijintegration.core.RojoDownloadService
import com.github.jnegrete2005.rojointellijintegration.core.RojoInitService
import com.github.jnegrete2005.rojointellijintegration.core.RojoProjectParser
import com.github.jnegrete2005.rojointellijintegration.core.RojoNode
import com.intellij.execution.filters.TextConsoleBuilderFactory
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory
import com.github.jnegrete2005.rojointellijintegration.core.RojoServerService
import com.github.jnegrete2005.rojointellijintegration.ui.utils.RojoNotifier
import com.intellij.icons.AllIcons
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleColoredComponent
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.treeStructure.Tree
import java.awt.BorderLayout
import java.awt.Component
import java.awt.FlowLayout
import javax.swing.*
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

class RojoToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val serverService = project.service<RojoServerService>()
        val initService = project.service<RojoInitService>()
        val downloadManager = project.service<RojoDownloadService>()
        val executableService = project.service<ExecutableService>()

        val consoleView = TextConsoleBuilderFactory.getInstance()
            .createBuilder(project)
            .console

        // --- PANEL 1: CONTROLES PRINCIPALES (Tu código original) ---
        val mainPanel = createMainPanel(project, initService, executableService, serverService, downloadManager, consoleView)

        // --- PANEL 2: MAPEO DE OBJETOS (NUEVO) ---
        val mappingPanel = createMappingPanel(project)

        // --- AÑADIR PESTAÑAS (TABS) ---
        val contentFactory = ContentFactory.getInstance()

        val controlsContent = contentFactory.createContent(mainPanel, "Controls", false)
        controlsContent.setDisposer {
            (mainPanel.getClientProperty("rojo.timer") as? Timer)?.stop()
        }
        val mappingContent = contentFactory.createContent(mappingPanel, "Object Mapping", false)

        toolWindow.contentManager.addContent(controlsContent)
        toolWindow.contentManager.addContent(mappingContent)
    }

    private fun createMappingPanel(project: Project): JPanel {
        val panel = JPanel(BorderLayout())
        val tree = Tree()
        tree.isRootVisible = true

        // ¡AQUÍ ESTÁ LA MAGIA! Llamamos a la clase externa que tiene todos los iconos nativos
        tree.cellRenderer = RojoTreeCellRenderer()

        val scrollPane = JBScrollPane(tree)

        // Botón para refrescar el árbol si el usuario cambia el JSON
        val refreshButton = JButton("Refresh Tree", AllIcons.Actions.Refresh)
        refreshButton.addActionListener {
            refreshTree(project, tree)
        }

        val topPanel = JPanel(FlowLayout(FlowLayout.LEFT)).apply { add(refreshButton) }

        panel.add(topPanel, BorderLayout.NORTH)
        panel.add(scrollPane, BorderLayout.CENTER)

        // Cargar el árbol por primera vez
        refreshTree(project, tree)

        return panel
    }

    // Función recursiva para convertir nuestro RojoNode en un nodo de Interfaz Gráfica
    private fun buildSwingTree(rojoNode: RojoNode): DefaultMutableTreeNode {
        val swingNode = DefaultMutableTreeNode(rojoNode)
        for (child in rojoNode.children) {
            swingNode.add(buildSwingTree(child))
        }
        return swingNode
    }

    private fun refreshTree(project: Project, tree: Tree) {
        val parser = RojoProjectParser()
        val rootNode = parser.parseProjectFile(project)

        if (rootNode != null) {
            val swingRoot = buildSwingTree(rootNode)
            tree.model = DefaultTreeModel(swingRoot)

            // Expandir el primer nivel por defecto
            if (tree.rowCount > 0) {
                tree.expandRow(0)
            }
        } else {
            tree.model = DefaultTreeModel(DefaultMutableTreeNode("No default.project.json found or invalid JSON."))
        }
    }

    // --- TU CÓDIGO ORIGINAL EMPAQUETADO EN UNA FUNCIÓN ---
    private fun createMainPanel(
        project: Project,
        initService: RojoInitService,
        executableService: ExecutableService,
        serverService: RojoServerService,
        downloadManager: RojoDownloadService,
        consoleView: com.intellij.execution.ui.ConsoleView
    ): JPanel {
        val statusLabel = SimpleColoredComponent().apply { alignmentX = Component.CENTER_ALIGNMENT }

        fun createUniformButton(text: String): JButton {
            return JButton(text).apply {
                alignmentX = Component.CENTER_ALIGNMENT
                preferredSize = java.awt.Dimension(200, 32)
                maximumSize = java.awt.Dimension(200, 32)
                minimumSize = java.awt.Dimension(200, 32)
            }
        }

        val installButton = createUniformButton("Install Rojo")
        val selectExecutableButton = createUniformButton("Select Rojo Installation")
        val initButton = createUniformButton("Initialize Project")
        val startButton = createUniformButton("Start Server")
        val stopButton = createUniformButton("Stop Server")

        fun refreshUiState() {
            val installed = initService.hasRojoExecutable()
            val initialized = initService.isProjectInitialized()
            val running = serverService.isRunning()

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

            installButton.isEnabled = !installed
            initButton.text = if (initialized) "Init / Repair Project" else "Initialize Project"
            startButton.isEnabled = installed && !running && initialized
            stopButton.isEnabled = running
        }

        val autoRefreshTimer = Timer(1500) { refreshUiState() }

        fun ensureInstalledWithPrompt(): Boolean {
            if (initService.hasRojoExecutable()) return true
            val result = Messages.showYesNoDialog(
                project, "Rojo is not installed. Do you want to install it now?", "Install Rojo",
                "Install", "Cancel", Messages.getQuestionIcon()
            )
            if (result != Messages.YES) {
                RojoNotifier.info(project, "Install Rojo", "Installation cancelled by user.")
                return false
            }
            downloadManager.installRojo(consoleView)
            RojoNotifier.info(project, "Install Rojo", "Installation started. Try again when it finishes.")
            refreshUiState()
            return false
        }

        installButton.addActionListener {
            downloadManager.installRojo(consoleView)
            RojoNotifier.info(project, "Install Rojo", "Installation started.")
            refreshUiState()
        }

        selectExecutableButton.addActionListener {
            // 1. Configure the file picker (only allow selecting single files, no folders)
            val descriptor = FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor().apply {
                title = "Select Custom Rojo Executable"
                description = "Choose the Rojo binary file on your system."
            }

            // 2. Open the dialog and wait for the user to pick something
            val selectedFile = FileChooser.chooseFile(descriptor, project, null)

            // 3. If they actually picked a file (and didn't hit cancel)
            if (selectedFile != null) {
                val path = selectedFile.path

                // Save it to your backend service
                executableService.setCustomExecutablePath(path)

                // Optional but helpful: Warn them if the file they picked isn't executable
                if (!executableService.isValidExecutable(path)) {
                    Messages.showWarningDialog(
                        project,
                        "Path saved, but the file might be missing execute permissions (+x) on Linux. The server might fail to start.",
                        "Potential Executable Issue"
                    )
                } else {
                    RojoNotifier.info(project, "Rojo Configuration", "Custom executable path saved successfully.")
                }

                // Refresh the UI so the status label updates
                refreshUiState()
            }
        }

        initButton.addActionListener {
            if (!ensureInstalledWithPrompt()) return@addActionListener
            initService.runRojoInit()
                .onSuccess {
                    RojoNotifier.info(project, "Initialize Project", "Rojo project initialized or repaired.")
                }
                .onFailure { error ->
                    RojoNotifier.error(project, "Initialize Project", error.message ?: "Initialization failed.")
                }
            refreshUiState()
        }

        startButton.addActionListener {
            if (!ensureInstalledWithPrompt()) return@addActionListener
            val started = serverService.startRojoServe(consoleView)
            if (started) {
                RojoNotifier.info(project, "Start Server", "Rojo server started.")
            } else {
                RojoNotifier.error(project, "Start Server", "Could not start Rojo server. Check configuration/executable.")
            }
            refreshUiState()
        }

        stopButton.addActionListener {
            serverService.stopRojoServe()
            RojoNotifier.info(project, "Stop Server", "Rojo server stopped.")
            refreshUiState()
        }

        val statusWrapper = JPanel(FlowLayout(FlowLayout.CENTER, 0, 0)).apply {
            isOpaque = false
            add(statusLabel)
        }

        val buttonPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(statusWrapper)
            add(Box.createVerticalStrut(10))
            add(installButton)
            add(Box.createVerticalStrut(6))
            add(selectExecutableButton)
            add(Box.createVerticalStrut(6))
            add(initButton)
            add(Box.createVerticalStrut(6))
            add(startButton)
            add(Box.createVerticalStrut(6))
            add(stopButton)
        }

        val topCenteredPanel = JPanel(FlowLayout(FlowLayout.CENTER, 0, 8)).apply { add(buttonPanel) }

        val mainPanel = JPanel(BorderLayout()).apply {
            add(topCenteredPanel, BorderLayout.CENTER)
        }

        mainPanel.putClientProperty("rojo.timer", autoRefreshTimer)

        refreshUiState()
        autoRefreshTimer.start()

        return mainPanel
    }

    override fun shouldBeAvailable(project: Project): Boolean = true
}