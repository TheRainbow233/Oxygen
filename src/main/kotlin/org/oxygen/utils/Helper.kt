package org.oxygen.utils

import org.oxygen.event.Event
import org.oxygen.event.events.WorldChangeEvent
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient

object Helper {

    var worldChange: WorldClient? = null

    @JvmField
    var frameCount: Long = 0L

    @JvmStatic
    fun onGameLoop() {
        frameCount++

        val world = MinecraftWrapper.world
        if (worldChange == null) {
            worldChange = world
            return
        }

        if (world == null) {
            worldChange = null
            return
        }

        if (worldChange != world) {
            worldChange = world
            WorldChangeEvent().call()
        }
    }

    fun onEvent(event: Event) {

    }
}