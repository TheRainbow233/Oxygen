package org.oxygen.module.modules.combat

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.event.events.PacketEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import net.minecraft.network.play.server.S12PacketEntityVelocity
import net.minecraft.network.play.server.S27PacketExplosion

@ModuleInfo(name = "Velocity", category = Category.Combat)
class Velocity : Module() {
    private val percentage by setting(NumberValue("Percentage", 0.0, 0.0, 100.0, 5.0))
    private val horizontalValue by setting(NumberValue("Horizontal", 0.0, 0.0, 1.0, 0.01))
    private val verticalValue by setting(NumberValue("Vertical", 0.0, 0.0, 1.0, 0.01))
    private val mode by setting(ModeValue("Mode", "Normal", arrayOf("Normal", "Simple", "AAC", "AAC2")))

    @EventTarget
    private fun onPacketReceive(event: PacketEvent) {
        displayName = mode
        if (event.packetType != PacketEvent.PacketType.Recieve) return
        val player = this.player ?: return
        val packet = event.packet

        if (packet is S12PacketEntityVelocity) {
            if (packet.entityID != player.entityId) return

            if (mode.equals("aac", ignoreCase = true)) {
                if (player.hurtTime > 0) {
                    player.motionX *= 0.6
                    player.motionZ *= 0.6
                }
            }

            when (mode.lowercase()) {
                "normal" -> event.isCancelled = true
                "simple" -> {
                    val horizontal = horizontalValue
                    val vertical = verticalValue
                    if (horizontal == 0.0 && vertical == 0.0) {
                        event.isCancelled = true
                    } else {
                        packet.motionX = (player.motionX * horizontal).toInt()
                        packet.motionY = (player.motionY * vertical).toInt()
                        packet.motionZ = (player.motionZ * horizontal).toInt()
                    }
                }
                "aac2" -> if (player.onGround) {
                    if (percentage == 0.0) {
                        event.isCancelled = true
                    } else {
                        packet.motionX = (packet.motionX * percentage / 100.0).toInt()
                        packet.motionY = (packet.motionY * percentage / 100.0).toInt()
                        packet.motionZ = (packet.motionZ * percentage / 100.0).toInt()
                    }
                }
            }
            return
        }

        if (packet is S27PacketExplosion) {
            when (mode.lowercase()) {
                "normal" -> event.isCancelled = true
                "simple" -> if (horizontalValue == 0.0 && verticalValue == 0.0) {
                    event.isCancelled = true
                }
                "aac2" -> if (player.onGround && percentage == 0.0) {
                    event.isCancelled = true
                }
            }
        }
    }
}
