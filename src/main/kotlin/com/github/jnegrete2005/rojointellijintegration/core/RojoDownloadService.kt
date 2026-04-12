package com.github.jnegrete2005.rojointellijintegration.core

import com.github.jnegrete2005.rojointellijintegration.settings.RojoSettingsState
import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.components.Service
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
import java.util.zip.ZipInputStream

@Service(Service.Level.PROJECT)
class RojoDownloadService(private val project: Project) {

    companion object {
        // 1. Detectamos el SO para saber si buscar "rojo.exe" o "rojo"
        private val ROJO_BINARY_NAME: String
            get() = if (SystemInfo.isWindows) "rojo.exe" else "rojo"

        /** Gets the target installation path based on the user's OS. */
        fun getDefaultInstallPath(): String {
            val settingRoute = RojoSettingsState.instance.customExecutablePath
            if (settingRoute.isEmpty()) {
                val userHome = System.getProperty("user.home")
                return "$userHome/.local/bin/$ROJO_BINARY_NAME"
            }

            return "$settingRoute/$ROJO_BINARY_NAME"
        }

        /** Checks if our custom install exists; if not, falls back to the system PATH. */
        fun getResolvedExecutablePath(): String {
            // 1. Leemos el "Disco Duro" de los ajustes
            val settings = RojoSettingsState.instance

            // 2. Si el usuario NO quiere la autodescarga y ha puesto una ruta válida, usamos la suya
            if (!settings.useAutoDownload && settings.customExecutablePath.isNotBlank()) {
                return settings.customExecutablePath
            }

            // 3. Si la autodescarga está activada, usamos la ruta por defecto donde tu plugin instala Rojo
            val defaultPath = getDefaultInstallPath()
            if (File(defaultPath).exists()) {
                return defaultPath
            }

            // 4. Último recurso: intentar usar el PATH global del sistema (Windows/Mac)
            return "rojo"
        }

        /** Comprueba si el ejecutable de Rojo realmente existe y está listo para usarse */
        fun hasRojoExecutable(): Boolean {
            val path = getResolvedExecutablePath()
            return path == "rojo" || File(path).exists()
        }
    }

    fun installRojo(consoleView: ConsoleView) {
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Installing Rojo", false) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = false

                val isMac = SystemInfo.isMac
                val isLinux = SystemInfo.isLinux && !SystemInfo.isAarch64
                val isWindows = SystemInfo.isWindows

                val downloadUrl: String
                val expectedSha256: String
                val installPath = getDefaultInstallPath()

                when {
                    isMac -> {
                        downloadUrl = "https://github.com/rojo-rbx/rojo/releases/download/v7.6.1/rojo-7.6.1-macos-x86_64.zip"
                        expectedSha256 = "MAC_SHA_HERE"
                    }
                    isLinux -> {
                        downloadUrl = "https://github.com/rojo-rbx/rojo/releases/download/v7.6.1/rojo-7.6.1-linux-x86_64.zip"
                        expectedSha256 = "LINUX_SHA_HERE"
                    }
                    isWindows -> { // URL para descargar en Windows
                        downloadUrl = "https://github.com/rojo-rbx/rojo/releases/download/v7.6.1/rojo-7.6.1-windows-x86_64.zip"
                        expectedSha256 = "WINDOWS_SHA_HERE"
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