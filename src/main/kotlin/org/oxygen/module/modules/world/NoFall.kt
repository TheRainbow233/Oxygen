package org.oxygen.module.modules.world

import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.MotionEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.ModeValue
import org.oxygen.utils.PlayerUtils

@ModuleInfo(name = "NoFall", category = Category.World)
class NoFall: Module() {

    val modeValue by setting(ModeValue("Mode", "GroundSpoof", arrayOf("GroundSpoof")))

    @EventTarget
    fun onEvent(event: MotionEvent) {
        displayName = modeValue
        if (modeValue.equals("GroundSpoof", true)) {
            if (mc.thePlayer.fallDistance > 2 || PlayerUtils.getDistanceToFall() > 2) {
                event.isGround = true
            }
        }
    }
}