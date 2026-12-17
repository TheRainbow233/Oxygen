package org.oxygen.event.events

import org.oxygen.event.Event
import net.minecraft.network.Packet

class PacketEvent(var packet: Packet<*>, val packetType: PacketType) : Event() {
    enum class PacketType {
        Send,
        Recieve
    }
}

