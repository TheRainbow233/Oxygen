package org.oxygen.module.modules.player

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.PacketEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import net.minecraft.network.play.server.S08PacketPlayerPosLook

@ModuleInfo(name = "NoRotate", category = Category.Player)
class NoRotate : Module() {

    @EventTarget
    private fun onPacket(event: PacketEvent) {
        if (event.packetType != PacketEvent.PacketType.Recieve) return
        val packet = event.packet as? S08PacketPlayerPosLook ?: return
        val player = this.player ?: return
        packet.yaw = player.rotationYaw
        packet.pitch = player.rotationPitch
    }
}
