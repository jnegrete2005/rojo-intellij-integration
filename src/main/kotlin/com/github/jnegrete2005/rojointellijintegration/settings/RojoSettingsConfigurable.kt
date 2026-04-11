package com.github.jnegrete2005.rojointellijintegration.settings

import com.github.jnegrete2005.rojointellijintegration.core.RojoDownloadManager
import com.intellij.openapi.options.Configurable
import javax.swing.JComponent

class RojoSettingsConfigurable : Configurable {

    private var mySettingsComponent: RojoSettingsComponent? = null

    override fun getDisplayName(): String = "Rojo"

    override fun createComponent(): JComponent {
        mySettingsComponent = RojoSettingsComponent()
        return mySettingsComponent!!.panel
    }

    override fun isModified(): Boolean {
        val settings = RojoSettingsState.instance
        var modified = mySettingsComponent!!.useAutoDownload != settings.useAutoDownload
        modified = modified || mySettingsComponent!!.customExecutablePath != settings.customExecutablePath
        return modified
    }

    override fun apply() {
        val settings = RojoSettingsState.instance
        settings.useAutoDownload = mySettingsComponent!!.useAutoDownload
        settings.customExecutablePath = mySettingsComponent!!.customExecutablePath
    }

    override fun reset() {
        val settings = RojoSettingsState.instance

        // 1. Cargamos el estado del checkbox (esto disparará el updateUIState del componente)
        mySettingsComponent!!.useAutoDownload = settings.useAutoDownload

        // 2. Cargamos la ruta
        if (settings.customExecutablePath.isBlank()) {
            // Si está vacío, mostramos la ruta por defecto para que el usuario la vea
            mySettingsComponent!!.customExecutablePath = com.github.jnegrete2005.rojointellijintegration.core.RojoDownloadManager.getDefaultInstallPath()
        } else {
            mySettingsComponent!!.customExecutablePath = settings.customExecutablePath
        }
    }

    override fun disposeUIResources() {
        mySettingsComponent = null
    }
}