package org.oxygen.gui.hud

import org.oxygen.module.modules.render.KeyStrokes
import net.minecraft.client.gui.ScaledResolution
import kotlin.math.roundToInt

class KeyStrokesHudElement(private val module: KeyStrokes) : HudElement("keystrokes", "KeyStrokes", 0f, 0f) {

    override fun render(sr: ScaledResolution): Boolean {
        setSize(module.boundsWidth().toFloat(), module.boundsHeight().toFloat())
        if (!placed) {
            placeDefault(15f, 170f, sr)
        }
        if (!module.toggle) {
            return false
        }
        module.drawAt(x.roundToInt(), y.roundToInt())
        return true
    }
}
