package com.github.jnegrete2005.rojointellijintegration.core

import com.intellij.ide.util.projectWizard.ModuleBuilder
import com.intellij.openapi.module.ModuleType
import com.intellij.openapi.roots.ModifiableRootModel
import javax.swing.Icon
import com.github.jnegrete2005.rojointellijintegration.ui.utils.RojoIcons
import com.intellij.util.IconUtil
// Heredamos de ModuleBuilder, la forma más nativa y estable de crear proyectos en IntelliJ
class RojoModuleBuilder : ModuleBuilder() {

    override fun getBuilderId(): String = "rojo.module.builder"

    // Esto hará que aparezca en la lista principal de lenguajes a la izquierda
    override fun getName(): String = "Rojo (Roblox)"
    override fun getPresentableName(): String = "Rojo (Roblox)"
    override fun getDescription(): String = "Genera un proyecto base de Roblox gestionado por Rojo."
    override fun getNodeIcon(): Icon = IconUtil.scale(RojoIcons.R, null, 0.5f)

    // Le decimos a IntelliJ que use un módulo vacío (ideal para Lua/Roblox)
    override fun getModuleType(): ModuleType<*> {
        return ModuleType.EMPTY
    }

    // Esta es la función mágica que IntelliJ llama de forma segura al crear el proyecto
    override fun setupRootModel(modifiableRootModel: ModifiableRootModel) {
        // 1. Configuramos la carpeta principal para que IntelliJ la reconozca
        doAddContentEntry(modifiableRootModel)

        // 2. Llamamos a nuestro motor de plantillas de forma silenciosa
        val project = modifiableRootModel.project
        val templateService = project.getService(RojoTemplateService::class.java)
        templateService.applyTemplate("rojo-basic", null)
    }
}