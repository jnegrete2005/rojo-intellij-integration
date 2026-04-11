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

/**
 * Project-level service responsible for executing Rojo CLI commands.
 *
 * Uses [GeneralCommandLine] and [OSProcessHandler] to launch rojo processes in
 * the background.  All stdout and stderr output is routed to a caller-supplied
 * [ConsoleView] so the user can follow progress directly in the tool window.
 *
 * **Executable path**: [ROJO_EXECUTABLE] is currently a placeholder string.
 * Dynamic resolution (e.g. PATH look-up, user preferences) will be implemented
 * in a future update.
 *
 * **Linux / Pop_OS! compatibility**: Before launching a process the service
 * checks whether the resolved binary has the executable permission bit set and
 * fixes it automatically when it does not — a common issue when rojo is
 * distributed as a downloaded binary rather than installed via a package manager.
 */
@Service(Service.Level.PROJECT)
class RojoProcessManager(private val project: Project) {

    companion object {
        /**
         * Placeholder path for the rojo binary.
         *
         * When the value is a bare name (no path separator), the OS will resolve
         * it through the PATH environment variable — which is the desired
         * behaviour when rojo is installed system-wide.  Replace this constant
         * (or add a settings UI) to support custom installation locations.
         */
        private const val ROJO_EXECUTABLE = "rojo"

        // ── Installer constants ───────────────────────────────────────────────
        private const val ROJO_DOWNLOAD_URL =
            "https://github.com/rojo-rbx/rojo/releases/download/v7.6.1/rojo-7.6.1-macos-aarch64.zip"

        /** SHA-256 digest of the ZIP archive, used to verify the download. */
        private const val ROJO_SHA256 =
            "0755a2cb8a0d8a49d05f9253aba8dd3858fd3474896193bca5a2ffa96c570047"

        /** Directory where the rojo binary will be written. */
        private const val ROJO_INSTALL_DIR = "~/.local/bin/"

        private const val ROJO_BINARY_NAME = "rojo"
    }

    /** Handle for the currently running `rojo serve` process, if any. */
    private var serveProcessHandler: OSProcessHandler? = null

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Executes `rojo init` in the project root.
     *
     * @param consoleView receives all process output.
     */
    fun runRojoInit(consoleView: ConsoleView) {
        // Get the root directory of whatever project the user has open
        val basePath = project.basePath

        if (basePath == null) {
            consoleView.print("Error: Could not determine the project path.\n", ConsoleViewContentType.ERROR_OUTPUT)
            return
        }

        // Check if default.project.json already exists in that folder
        val configFile = File(basePath, "default.project.json")

        if (configFile.exists()) {
            consoleView.print("Skipping init: Rojo project already initialized (default.project.json found).\n", ConsoleViewContentType.SYSTEM_OUTPUT)
        } else {
            consoleView.print("Initializing new Rojo project...\n", ConsoleViewContentType.SYSTEM_OUTPUT)
            executeRojoCommand(consoleView, "init")
        }
    }

    /**
     * Starts `rojo serve` in the project root.
     *
     * If a `rojo serve` process is already running it is stopped first so only
     * one server instance is active at a time.
     *
     * @param consoleView receives all process output.
     */
    fun startRojoServe(consoleView: ConsoleView) {
        stopRojoServe()
        serveProcessHandler = executeRojoCommand(consoleView, "serve")
    }

    /**
     * Gracefully terminates the running `rojo serve` process.
     *
     * This is a no-op when no server process is active.
     */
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

    /**
     * Downloads the Rojo binary for macOS aarch64 from GitHub Releases,
     * verifies its SHA-256 checksum, extracts it from the ZIP archive, and
     * writes it to [ROJO_INSTALL_DIR].
     *
     * The entire operation runs on a background thread via [ProgressManager] so
     * the IDE UI stays responsive.  All progress and errors are reported to
     * [consoleView].
     *
     * **Permissions note**: `/usr/local/bin` is typically root-owned on Apple
     * Silicon Macs.  If the IDE process does not have write access the method
     * prints a manual-install command to [consoleView] instead of crashing.
     *
     * @param consoleView receives progress messages and errors.
     */
    fun installRojo(consoleView: ConsoleView) {
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Installing Rojo", false) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = false

                // ── Step 1: Download ─────────────────────────────────────────
                indicator.text = "Downloading Rojo v7.6.1..."
                consoleView.print(
                    "Rojo: Downloading from $ROJO_DOWNLOAD_URL\n",
                    ConsoleViewContentType.SYSTEM_OUTPUT
                )

                val zipBytes = try {
                    downloadZip(indicator, consoleView)
                } catch (e: Exception) {
                    consoleView.print(
                        "Rojo: Download failed — ${e.message}\n",
                        ConsoleViewContentType.ERROR_OUTPUT
                    )
                    thisLogger().warn("Rojo install: download failed", e)
                    return
                }

                // ── Step 2: Verify SHA-256 ───────────────────────────────────
                indicator.text = "Verifying checksum..."
                indicator.fraction = 0.70
                consoleView.print("Rojo: Verifying SHA-256 checksum...\n", ConsoleViewContentType.SYSTEM_OUTPUT)

                val actualHash = MessageDigest.getInstance("SHA-256")
                    .digest(zipBytes)
                    .joinToString("") { "%02x".format(it) }

                if (!actualHash.equals(ROJO_SHA256, ignoreCase = true)) {
                    consoleView.print(
                        "Rojo: Checksum mismatch — aborting installation.\n" +
                        "  Expected : $ROJO_SHA256\n" +
                        "  Actual   : $actualHash\n",
                        ConsoleViewContentType.ERROR_OUTPUT
                    )
                    return
                }
                consoleView.print("Rojo: Checksum OK.\n", ConsoleViewContentType.SYSTEM_OUTPUT)

                // ── Step 3: Extract binary from ZIP ──────────────────────────
                indicator.text = "Extracting binary..."
                indicator.fraction = 0.85
                consoleView.print("Rojo: Extracting binary from ZIP...\n", ConsoleViewContentType.SYSTEM_OUTPUT)

                val binaryBytes = try {
                    extractFromZip(zipBytes)
                } catch (e: Exception) {
                    consoleView.print(
                        "Rojo: Extraction failed — ${e.message}\n",
                        ConsoleViewContentType.ERROR_OUTPUT
                    )
                    thisLogger().warn("Rojo install: extraction failed", e)
                    return
                }

                // ── Step 4: Write to /usr/.local/bin/ ─────────────────────
                indicator.text = "Installing to $ROJO_INSTALL_DIR..."
                indicator.fraction = 0.95

                val destination = File(ROJO_INSTALL_DIR)
                consoleView.print(
                    "Rojo: Installing to ${destination.absolutePath}...\n",
                    ConsoleViewContentType.SYSTEM_OUTPUT
                )

                try {
                    destination.writeBytes(binaryBytes)
                    destination.setExecutable(true, /* ownerOnly = */ false)
                    indicator.fraction = 1.0
                    consoleView.print(
                        "Rojo: Installed successfully to ${destination.absolutePath}\n",
                        ConsoleViewContentType.SYSTEM_OUTPUT
                    )
                    thisLogger().info("Rojo install: wrote binary to ${destination.absolutePath}")
                } catch (e: IOException) {
                    consoleView.print(
                        "Rojo: Could not write to ${destination.absolutePath} — ${e.message}\n",
                        ConsoleViewContentType.ERROR_OUTPUT
                    )
                    thisLogger().warn("Rojo install: write to ${destination.absolutePath} failed", e)
                }
            }
        })
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /**
     * Builds a [GeneralCommandLine] for the given [args], ensures the binary is
     * executable (Linux / Pop_OS! fix), launches an [OSProcessHandler], and
     * pipes all output to [consoleView].
     *
     * @param consoleView receives stdout and stderr output.
     * @param args        CLI arguments appended after the executable, e.g. `"init"` or `"serve"`.
     * @return the started [OSProcessHandler], or `null` if the process could not be launched.
     */
    private fun executeRojoCommand(consoleView: ConsoleView, vararg args: String): OSProcessHandler? {
        val workingDir = project.basePath?.let { File(it) } ?: run {
            consoleView.print(
                "Rojo: Error — could not determine project base directory.\n",
                ConsoleViewContentType.ERROR_OUTPUT
            )
            return null
        }

        return try {
            val commandLine = GeneralCommandLine(ROJO_EXECUTABLE, *args)
                .withWorkDirectory(workingDir)
                .withCharset(StandardCharsets.UTF_8)

            // Ensure the binary has the executable permission on Linux/Unix.
            ensureExecutable(commandLine.exePath, consoleView)

            val handler = OSProcessHandler(commandLine)
            // Appends "[Process finished with exit code N]" to the console automatically.
            ProcessTerminatedListener.attach(handler)
            // Route all process stdout/stderr to the shared console view.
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

    /**
     * Sets the executable permission bit on [executablePath] when it points to
     * an existing file that is not yet executable.
     *
     * This is a no-op on Windows and when [executablePath] is a bare command
     * name (i.e. resolved through PATH at runtime).
     *
     * @param executablePath absolute or relative path to the rojo binary.
     * @param consoleView    optional console view for diagnostic messages.
     */
    private fun ensureExecutable(executablePath: String, consoleView: ConsoleView? = null) {
        // Skip on Windows — permission bits are not applicable.
        if (System.getProperty("os.name", "").lowercase().contains("win")) return

        val file = File(executablePath)
        if (file.exists() && !file.canExecute()) {
            // Grant execute permission to all users (owner, group, others) so the
            // binary is runnable regardless of which user account launched the IDE.
            if (file.setExecutable(true, /* ownerOnly = */ false)) {
                thisLogger().info("RojoProcessManager: set +x on '$executablePath'")
            } else {
                val warning = "Rojo: Warning — could not set executable permission on '$executablePath'.\n"
                consoleView?.print(warning, ConsoleViewContentType.SYSTEM_OUTPUT)
                thisLogger().warn(warning)
            }
        }
    }

    /**
     * Downloads [ROJO_DOWNLOAD_URL] and returns the raw ZIP bytes.
     *
     * Progress is reported to [indicator] in the range 0.0–0.65 so that later
     * steps (checksum, extract, write) have room on the 0–100 % scale.
     *
     * GitHub Releases use HTTP redirects; [HttpClient.Redirect.NORMAL] follows
     * them automatically (same-protocol redirects only, which is all GitHub needs).
     *
     * @throws IOException if the server returns a non-200 status.
     */
    private fun downloadZip(indicator: ProgressIndicator, consoleView: ConsoleView): ByteArray {
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build()

        val request = HttpRequest.newBuilder()
            .uri(URI.create(ROJO_DOWNLOAD_URL))
            .GET()
            .build()

        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())

        if (response.statusCode() != 200) {
            throw IOException("Server returned HTTP ${response.statusCode()}")
        }

        // content-length may be absent; fall back to indeterminate progress.
        val totalBytes = response.headers().firstValueAsLong("content-length").orElse(-1L)

        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        var downloaded = 0L

        response.body().use { input ->
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                output.write(buffer, 0, read)
                downloaded += read
                if (totalBytes > 0) {
                    indicator.fraction = (downloaded.toDouble() / totalBytes) * 0.65
                }
            }
        }

        consoleView.print(
            "Rojo: Downloaded ${downloaded / 1_024} KB.\n",
            ConsoleViewContentType.SYSTEM_OUTPUT
        )
        return output.toByteArray()
    }

    /**
     * Finds the first non-directory ZIP entry whose bare filename equals
     * [ROJO_BINARY_NAME] and returns its contents.
     *
     * Using [File.name] on the entry name strips any leading directory
     * components (e.g. `rojo-7.6.1/rojo` → `rojo`), so the archive layout
     * does not matter.
     *
     * @throws IllegalStateException if no matching entry is found.
     */
    private fun extractFromZip(zipBytes: ByteArray): ByteArray {
        ZipInputStream(zipBytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val fileName = File(entry.name).name   // strip any parent directories
                if (!entry.isDirectory && fileName == ROJO_BINARY_NAME) {
                    return zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        throw IllegalStateException("Binary '$ROJO_BINARY_NAME' not found inside the ZIP archive.")
    }
}
