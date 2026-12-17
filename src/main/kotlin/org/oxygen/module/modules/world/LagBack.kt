package org.oxygen.module.modules.world

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.PacketEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.modules.movement.Fly
import org.oxygen.module.setting.BooleanValue
import net.minecraft.network.play.server.S08PacketPlayerPosLook

@ModuleInfo(name = "LagBack", category = Category.World)
class LagBack: Module() {

    val flyCheck by setting(BooleanValue("FlyCheck", true))

    @EventTarget
    fun onPacket(event: PacketEvent) {
        if (event.packet is S08PacketPlayerPosLook) {
            val s08 = event.packet as S08PacketPlayerPosLook
            if (flyCheck) {
                s08.yaw = mc.thePlayer.rotationYaw
                s08.pitch = mc.thePlayer.rotationPitch
                val fly = Oxygen.moduleManager.getModule(Fly::class.java) as Fly
                fly.level = -5
                fly.toggle = false
            }
        }
    }
}