package com.github.jnegrete2005.rojointellijintegration.core

import com.github.jnegrete2005.rojointellijintegration.settings.RojoSettingsState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import java.io.File

@Service(Service.Level.PROJECT)
class ExecutableService(private val project: Project) {

    /**
     * * Helper to grab the current project's settings state.
     */
    private val settingsState: RojoSettingsState
        get() = project.service<RojoSettingsState>()

    /**
     * Gets the custom path from settings. Returns null if it's empty.
     */
    fun getCustomExecutablePath(): String? {
        val path = settingsState.customExecutablePath
        return path.ifBlank { null }
    }

    /**
     * Updates the custom executable path in the settings state.
     * The UI Settings Configurable will call this when the user clicks "Apply".
     */
    fun setCustomExecutablePath(path: String?) {
        settingsState.customExecutablePath = path ?: ""
    }

    /**
     * The Ultimate Source of Truth for the Rojo path.
     * 1. Checks if the user has a valid custom path set in their settings.
     * 2. If not, falls back to the default downloaded ~/.local/bin/rojo or system PATH.
     */
    fun getResolvedExecutablePath(): String {
        val customPath = getCustomExecutablePath()

        // If the user specified a custom path, and the file actually exists, use it!
        if (customPath != null && isValidExecutable(customPath)) {
            return customPath
        }

        // Otherwise, fall back to our previous logic (custom install or system PATH)
        return RojoDownloadService.getResolvedExecutablePath()
    }

    /**
     * Utility to verify if a selected string path is actually a valid executable.
     * You will need this later for the Settings UI to show an error if the user
     * picks a random text file instead of the actual Rojo binary!
     */
    fun isValidExecutable(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val file = File(path)
        // Ensure it exists, is an actual file (not a folder), and the OS allows us to run it
        return file.exists() && file.isFile && file.canExecute()
    }
}