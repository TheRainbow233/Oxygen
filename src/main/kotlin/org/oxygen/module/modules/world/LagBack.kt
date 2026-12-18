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
import org.oxygen.module.modules.client.Notification
import org.oxygen.module.modules.movement.Speed

@ModuleInfo(name = "LagBack", category = Category.World)
class LagBack: Module() {

    val flyCheck by setting(BooleanValue("FlyCheck", true))
    val speedCheck by setting(BooleanValue("SpeedCheck", true))

    @EventTarget
    fun onPacket(event: PacketEvent) {
        if (event.packet is S08PacketPlayerPosLook) {
            val s08 = event.packet as S08PacketPlayerPosLook
            if (flyCheck) {
                val fly = Oxygen.moduleManager.getModule(Fly::class.java) as Fly?
                if (fly != null && fly.toggle) {
                    fly.toggle = false
                    Notification.warn("LagBack", "${fly.name} AutoDisable")
                }
            }
            if (speedCheck) {
                val speed = Oxygen.moduleManager.getModule(Speed::class.java) as Speed?
                if (speed != null && speed.toggle) {
                    speed.toggle = false
                    Notification.warn("LagBack", "${speed.name} AutoDisable")
                }
            }
        }
    }
}