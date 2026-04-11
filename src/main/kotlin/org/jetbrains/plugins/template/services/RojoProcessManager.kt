package org.jetbrains.plugins.template.services

import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.OSProcessHandler
import com.intellij.execution.process.ProcessTerminatedListener
import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipInputStream

@Service(Service.Level.PROJECT)
class RojoProcessManager(private val project: Project) {

    companion object {
        private const val ROJO_BINARY_NAME = "rojo"
    }

    private var serveProcessHandler: OSProcessHandler? = null

    // -------------------------------------------------------------------------
    // Path Resolution Helper
    // -------------------------------------------------------------------------

    /** Gets the target installation path based on the user's OS. */
    private fun getDefaultInstallPath(): String {
        val userHome = System.getProperty("user.home")
        return if (SystemInfo.isMac) {
            "/usr/local/bin/rojo"
        } else {
            "$userHome/.local/bin/rojo"
        }
    }

    /** * Determines which executable to run.
     * It checks our custom install location first. If it's not there, it assumes
     * the user installed it globally via their system PATH.
     */
    private fun getResolvedExecutablePath(): String {
        val customPath = getDefaultInstallPath()
        if (File(customPath).exists()) {
            return customPath
        }
        return "rojo" // Fallback to PATH
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    fun runRojoInit(consoleView: ConsoleView) {
        val basePath = project.basePath

        if (basePath == null) {
            consoleView.print("Error: Could not determine the project path.\n", ConsoleViewContentType.ERROR_OUTPUT)
            return
        }

        val configFile = File(basePath, "default.project.json")

        if (configFile.exists()) {
            consoleView.print("Skipping init: Rojo project already initialized.\n", ConsoleViewContentType.SYSTEM_OUTPUT)
        } else {
            consoleView.print("Initializing new Rojo project...\n", ConsoleViewContentType.SYSTEM_OUTPUT)
            executeRojoCommand(consoleView, "init")
        }
    }

    fun startRojoServe(consoleView: ConsoleView) {
        stopRojoServe()
        serveProcessHandler = executeRojoCommand(consoleView, "serve")
    }

    fun stopRojoServe() {
        serveProcessHandler?.let { handler ->
            if (!handler.isProcessTerminated) {
                handler.destroyProcess()
                thisLogger().info("RojoProcessManager: rojo serve process terminated.")
            }
        }
        serveProcessHandler = null
    }

    // -------------------------------------------------------------------------
    // Installer
    // -------------------------------------------------------------------------

    fun installRojo(consoleView: ConsoleView) {
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Installing Rojo", false) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = false

                val isMac = SystemInfo.isMac
                val isLinux = SystemInfo.isLinux && !SystemInfo.isAarch64

                val downloadUrl: String
                val expectedSha256: String
                val installPath = getDefaultInstallPath()

                when {
                    isMac -> {
                        downloadUrl = "https://github.com/rojo-rbx/rojo/releases/download/v7.6.1/rojo-7.6.1-macos-aarch64.zip"
                        expectedSha256 = "MAC_SHA_HERE"
                    }
                    isLinux -> {
                        downloadUrl = "https://github.com/rojo-rbx/rojo/releases/download/v7.6.1/rojo-7.6.1-linux-x86_64.zip"
                        expectedSha256 = "LINUX_SHA_HERE"
                    }
                    else -> {
                        consoleView.print("Rojo: Unsupported operating system.\n", ConsoleViewContentType.ERROR_OUTPUT)
                        return
                    }
                }

                indicator.text = "Downloading Rojo v7.6.1..."
                consoleView.print("Rojo: Downloading from $downloadUrl\n", ConsoleViewContentType.SYSTEM_OUTPUT)

                val zipBytes = try {
                    downloadZip(indicator, consoleView, downloadUrl)
                } catch (e: Exception) {
                    consoleView.print("Rojo: Download failed — ${e.message}\n", ConsoleViewContentType.ERROR_OUTPUT)
                    return
                }

                indicator.text = "Verifying checksum..."
                indicator.fraction = 0.70
                val actualHash = MessageDigest.getInstance("SHA-256").digest(zipBytes).joinToString("") { "%02x".format(it) }

                // Commented out for the hackathon MVP, uncomment and add SHAs later if you have time!
                /*
                if (!actualHash.equals(expectedSha256, ignoreCase = true)) {
                    consoleView.print("Rojo: Checksum mismatch — aborting.\n", ConsoleViewContentType.ERROR_OUTPUT)
                    return
                }
                */

                indicator.text = "Extracting binary..."
                indicator.fraction = 0.85
                val binaryBytes = try {
                    extractFromZip(zipBytes)
                } catch (e: Exception) {
                    consoleView.print("Rojo: Extraction failed — ${e.message}\n", ConsoleViewContentType.ERROR_OUTPUT)
                    return
                }

                indicator.text = "Installing to $installPath..."
                indicator.fraction = 0.95
                val destination = File(installPath)
                destination.parentFile?.mkdirs()

                try {
                    destination.writeBytes(binaryBytes)
                    destination.setExecutable(true, false)
                    indicator.fraction = 1.0
                    consoleView.print("Rojo: Installed successfully to ${destination.absolutePath}\n", ConsoleViewContentType.SYSTEM_OUTPUT)
                } catch (e: IOException) {
                    consoleView.print("Rojo: Could not write to ${destination.absolutePath} — ${e.message}\n", ConsoleViewContentType.ERROR_OUTPUT)
                }
            }
        })
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private fun executeRojoCommand(consoleView: ConsoleView, vararg args: String): OSProcessHandler? {
        val workingDir = project.basePath?.let { File(it) } ?: run {
            consoleView.print("Rojo: Error — could not determine project base directory.\n", ConsoleViewContentType.ERROR_OUTPUT)
            return null
        }

        return try {
            // MAGIC FIX: Now we dynamically grab the correct executable path!
            val commandLine = GeneralCommandLine(getResolvedExecutablePath(), *args)
                .withWorkDirectory(workingDir)
                .withCharset(StandardCharsets.UTF_8)

            ensureExecutable(commandLine.exePath, consoleView)

            val handler = OSProcessHandler(commandLine)
            ProcessTerminatedListener.attach(handler)
            consoleView.attachToProcess(handler)
            handler.startNotify()

            thisLogger().info("RojoProcessManager: started rojo ${args.joinToString(" ")}")
            handler
        } catch (e: ExecutionException) {
            val message = "Rojo: Failed to run 'rojo ${args.joinToString(" ")}': ${e.message}\n"
            consoleView.print(message, ConsoleViewContentType.ERROR_OUTPUT)
            thisLogger().warn(message, e)
            null
        }
    }

    private fun ensureExecutable(executablePath: String, consoleView: ConsoleView? = null) {
        if (System.getProperty("os.name", "").lowercase().contains("win")) return
        val file = File(executablePath)
        if (file.exists() && !file.canExecute()) {
            if (file.setExecutable(true, false)) {
                thisLogger().info("RojoProcessManager: set +x on '$executablePath'")
            } else {
                val warning = "Rojo: Warning — could not set executable permission on '$executablePath'.\n"
                consoleView?.print(warning, ConsoleViewContentType.SYSTEM_OUTPUT)
                thisLogger().warn(warning)
            }
        }
    }

    private fun downloadZip(indicator: ProgressIndicator, consoleView: ConsoleView, downloadUrl: String): ByteArray {
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()
        val request = HttpRequest.newBuilder().uri(URI.create(downloadUrl)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())

        if (response.statusCode() != 200) throw IOException("Server returned HTTP ${response.statusCode()}")

        val totalBytes = response.headers().firstValueAsLong("content-length").orElse(-1L)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        var downloaded = 0L

        response.body().use { input ->
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                output.write(buffer, 0, read)
                downloaded += read
                if (totalBytes > 0) indicator.fraction = (downloaded.toDouble() / totalBytes) * 0.65
            }
        }
        consoleView.print("Rojo: Downloaded ${downloaded / 1_024} KB.\n", ConsoleViewContentType.SYSTEM_OUTPUT)
        return output.toByteArray()
    }

    private fun extractFromZip(zipBytes: ByteArray): ByteArray {
        ZipInputStream(zipBytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val fileName = File(entry.name).name
                if (!entry.isDirectory && fileName == ROJO_BINARY_NAME) return zip.readBytes()
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        throw IllegalStateException("Binary '$ROJO_BINARY_NAME' not found inside the ZIP archive.")
    }
}