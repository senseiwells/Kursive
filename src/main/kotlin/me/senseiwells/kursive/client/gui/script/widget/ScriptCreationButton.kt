package me.senseiwells.kursive.client.gui.script.widget

import me.senseiwells.kursive.client.config.KursiveClientConfig
import me.senseiwells.kursive.client.gui.script.ScriptCreationScreen
import me.senseiwells.kursive.client.gui.script.ScriptsScreen
import me.senseiwells.kursive.client.gui.script.client.ClientScriptsScreen
import me.senseiwells.kursive.client.sync.ClientRemoteScriptsManager
import me.senseiwells.kursive.client.utils.setActiveAndTooltip
import me.senseiwells.kursive.common.permissions.KursivePermissions
import me.senseiwells.kursive.common.utils.kursive
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ScaledWidgetSprites
import net.minecraft.client.gui.components.SpriteIconButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.network.chat.Component

class ScriptCreationButton(
    private val minecraft: Minecraft,
    private val screen: ScriptsScreen
): SpriteIconButton(0, 0, 20, 20, NAME, ScaledWidgetSprites(CREATE, 16, 16), DisplayState.ICON_ONLY, { }, Tooltip.create(NAME), { NAME }, false) {
    override fun extractContents(graphics: GuiGraphicsExtractor) {
        if (!this.hasPermissionToCreate()) {
            this.setActiveAndTooltip(false, KursivePermissions.CREATE_REMOTE_SCRIPTS.message())
        } else {
            this.setActiveAndTooltip(true, this.message)
        }

        super.extractContents(graphics)
    }

    override fun onPress(input: InputWithModifiers) {
        this.minecraft.gui.setScreen(ScriptCreationScreen(this.screen))
    }

    private fun hasPermissionToCreate(): Boolean {
        if (this.screen is ClientScriptsScreen) {
            return true
        }

        if (KursiveClientConfig.instance.treatIntegratedAsLocal) {
            val minecraft = Minecraft.getInstance()
            if (minecraft.hasSingleplayerServer()) {
                return true
            }
        }

        return ClientRemoteScriptsManager.hasPermission(KursivePermissions.CREATE_REMOTE_SCRIPTS)
    }

    companion object {
        private val NAME = Component.literal("Create New Script")

        private val CREATE = kursive("icon/create")
    }
}