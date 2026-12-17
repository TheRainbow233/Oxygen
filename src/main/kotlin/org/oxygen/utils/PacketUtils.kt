package org.oxygen.utils

import net.minecraft.client.Minecraft
import net.minecraft.network.Packet
import java.util.*

object PacketUtils {
    var mc: Minecraft = Minecraft.getMinecraft()

    fun ServerIP(): String? {
        return if (mc.currentServerData == null) null else mc.currentServerData.serverIP.lowercase(Locale.getDefault())
    }

    fun isSinglePlayer(): Boolean {
        return mc.isIntegratedServerRunning
    }

    @JvmStatic
    fun sendPacketNoEvent(packet: Packet<*>?) {
        mc.netHandler.networkManager.sendPacket(packet)
    }
}
