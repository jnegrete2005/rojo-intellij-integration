package com.github.jnegrete2005.rojointellijintegration.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.util.xmlb.XmlSerializerUtil

// Le decimos al IDE que guarde esto a nivel de Aplicación (para todos los proyectos)
@State(
    name = "com.github.jnegrete2005.rojointellijintegration.settings.RojoSettingsState",
    storages = [Storage("RojoPluginSettings.xml")]
)
class RojoSettingsState : PersistentStateComponent<RojoSettingsState> {


    var useAutoDownload: Boolean = true
    var customExecutablePath: String = ""

    override fun getState(): RojoSettingsState {
        return this
    }

    override fun loadState(state: RojoSettingsState) {
        XmlSerializerUtil.copyBean(state, this)
    }

    companion object {
        val instance: RojoSettingsState
            get() = ApplicationManager.getApplication().getService(RojoSettingsState::class.java)
    }
}