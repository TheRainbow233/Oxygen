package org.oxygen.module.modules.render

import org.oxygen.annotations.EventTarget
import org.oxygen.module.setting.ModeValue
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import net.minecraft.potion.Potion
import net.minecraft.potion.PotionEffect

@ModuleInfo(name = "Fullbright", category = Category.Render)
class Fullbright : Module() {
    private val mode by setting(ModeValue("Mode", "Gamma", arrayOf("Gamma", "Potion")))
    var oldGammaSetting = 0f

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        displayName = mode
        if (mode.equals("Gamma", true)) {
            oldGammaSetting = mc.gameSettings.gammaSetting
            mc.gameSettings.gammaSetting = 1000.0f
        }
        if (mode.equals("Potion", true)) {
            mc.thePlayer.addPotionEffect(PotionEffect(Potion.nightVision.getId(), 4000, 1))
        }
    }

    override fun onEnable() {}
    override fun onDisable() {
        mc.gameSettings.gammaSetting = oldGammaSetting
    }
}