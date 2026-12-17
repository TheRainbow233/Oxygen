package org.oxygen.utils

import org.oxygen.module.Module
import net.minecraft.client.Minecraft

object InventoryActionLock {

    private var lastTick = -1
    private var lastOwner: Module? = null

    private fun currentTick(): Int {
        val player = MinecraftWrapper.player ?: return -1
        return player.ticksExisted
    }

    fun canAct(module: Module): Boolean {
        val tick = currentTick()
        if (tick < 0) return false
        return lastTick != tick || lastOwner === module
    }

    fun markAction(module: Module) {
        lastTick = currentTick()
        lastOwner = module
    }

    fun clearOwner(module: Module) {
        if (lastOwner === module) {
            lastTick = -1
            lastOwner = null
        }
    }
}
