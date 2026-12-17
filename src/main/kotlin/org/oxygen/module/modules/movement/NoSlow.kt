package org.oxygen.module.modules.movement

import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.MotionEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.modules.combat.KillAura
import org.oxygen.module.setting.BooleanValue
import org.oxygen.utils.PlayerUtils
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement

@ModuleInfo(name = "NoSlow", category = Category.Movement)
class NoSlow: Module() {

    val packet by setting(BooleanValue("Packet", false))

    @EventTarget
    fun onEvent(event: MotionEvent) {
        if (event.motionType == MotionEvent.MotionType.POST) {
            if (packet && mc.thePlayer.isBlocking && PlayerUtils.isMoving() && KillAura.target != null) {
                mc.netHandler.addToSendQueue(C08PacketPlayerBlockPlacement(mc.thePlayer.inventory.getCurrentItem()))
            }
        }
    }
}