package me.senseiwells.kursive.client.gui.script.widget

import me.senseiwells.kursive.client.script.executable.ScriptHandle
import me.senseiwells.kursive.client.sync.ClientRemoteScriptsManager
import me.senseiwells.kursive.client.utils.setActiveAndTooltip
import me.senseiwells.kursive.common.permissions.KursivePermissions
import me.senseiwells.kursive.common.utils.kursive
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.ScaledWidgetSprites
import net.minecraft.client.gui.components.SpriteIconButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.network.chat.Component

class ScriptToggleButton(
    private val script: ScriptHandle
): SpriteIconButton(0, 0, 20, 20, NAME, START, DisplayState.ICON_ONLY, { }, Tooltip.create(NAME), { NAME }, false) {
    override fun extractContents(graphics: GuiGraphicsExtractor) {
        this.message = if (this.script.isRunning()) Component.literal("Stop Script") else Component.literal("Start Script")

        if (!ClientRemoteScriptsManager.hasPermission(this.script, KursivePermissions.RUN_REMOTE_SCRIPTS)) {
            this.setActiveAndTooltip(false, KursivePermissions.RUN_REMOTE_SCRIPTS.message())
        } else {
            this.setActiveAndTooltip(true, this.message)
        }

        if (!this.extractLoadingStateIfLoading(graphics)) {
            this.extractDefaultSprite(graphics)
            val sprite = if (this.script.isRunning()) STOP else START
            sprite.extractCenteredSprite(this, graphics)
        }
    }

    override fun onPress(input: InputWithModifiers) {
        this.script.toggle()
    }

    companion object {
        private val NAME = Component.literal("Toggle Script")

        private val START = ScaledWidgetSprites(kursive("icon/start"), 14)
        private val STOP = ScaledWidgetSprites(kursive("icon/stop"), 14)
    }
}