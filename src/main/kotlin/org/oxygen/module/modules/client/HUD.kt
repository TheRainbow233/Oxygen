package org.oxygen.module.modules.client

import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.RenderGuiEvent
import org.oxygen.gui.hud.HudManager
import org.oxygen.gui.hud.LogoHudElement
import org.oxygen.gui.hud.ModListHudElement
import org.oxygen.gui.hud.PotionHudElement
import org.oxygen.gui.hud.ScaffoldBlocksHudElement
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.render.BlurEngine
import java.awt.Color

@ModuleInfo(name = "HUD", category = Category.ClientSetting)
class HUD: Module() {

    val guiAnimation by setting(BooleanValue("GuiAnimation", true))
    val blur by setting(BooleanValue("Blur", true))

    val blurKernel by setting(
        ModeValue("BlurKernel", "Jello", arrayOf("Jello", "Kawase"), { blur }) { syncBlurEngine() }
    )

    val blurStrength by setting(
        NumberValue("BlurAmount", 100.0, 0.0, 100.0, 5.0, { blur }) { syncBlurEngine() }
    )

    val glow by setting(BooleanValue("Glow", false, null) { syncBlurEngine() })

    private val glowColors = linkedMapOf(
        "Black" to Color(25, 25, 25, 255),
        "Blue" to Color(BlurEngine.DEFAULT_GLOW_COLOR and 0xFFFFFF),
        "White" to Color(255, 255, 255),
        "Purple" to Color(183, 156, 255),
        "Red" to Color(255, 138, 138),
        "Green" to Color(155, 232, 176)
    )

    val glowColor by setting(
        ModeValue("GlowColor", "Black", glowColors.keys.toTypedArray(), { glow }) {
            syncBlurEngine()
        }
    )
    val glowSize by setting(
        NumberValue("GlowSize", 8.0, 1.0, 24.0, 1.0, { glow }) { syncBlurEngine() }
    )
    val glowOpacity by setting(
        NumberValue("GlowOpacity", 60.0, 0.0, 100.0, 5.0, { glow }) { syncBlurEngine() }
    )

    val array by setting(BooleanValue("ModList", true))
    val watermark by setting(BooleanValue("Watermark", true))

    init {
        syncBlurEngine()

        HudManager.register(LogoHudElement(this))
        HudManager.register(ModListHudElement(this))
        HudManager.register(PotionHudElement(this))
        HudManager.register(ScaffoldBlocksHudElement(this))
    }

    private fun syncBlurEngine() {
        BlurEngine.kernel = if (blurKernel.equals("Kawase", ignoreCase = true)) {
            BlurEngine.Kernel.KAWASE
        } else {
            BlurEngine.Kernel.JELLO
        }
        BlurEngine.strength = (blurStrength / 100.0).toFloat()
        BlurEngine.glow = if (glow) {
            BlurEngine.Glow(
                glowColorOf(glowColor),
                glowSize.toFloat(),
                (glowOpacity / 100.0).toFloat()
            )
        } else {
            null
        }
    }

    private fun glowColorOf(name: String): Int =
        glowColors.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.rgb
            ?: BlurEngine.DEFAULT_GLOW_COLOR

    @EventTarget
    private fun onEvent(event: RenderGuiEvent) {
        if (!this.mc.gameSettings.showDebugInfo) {
            HudManager.render(event.sr)
        }
    }
}
