package org.oxygen.utils

import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.inventory.ContainerChest
import org.oxygen.Oxygen
import org.oxygen.module.modules.player.ChestStealer
import org.oxygen.utils.timer.TimerUtil

object ChestStealerUtils {

    private val mc: Minecraft = Minecraft.getMinecraft()
    private val timer = TimerUtil()

    private fun module(): ChestStealer? = Oxygen.moduleManager.getModule("ChestStealer") as? ChestStealer

    fun isSmartMode(): Boolean {
        val module = module() ?: return false
        return module.smartEnabled && ItemNeeds.hasActiveConsumer()
    }

    fun loot(container: ContainerChest, player: EntityPlayerSP): Boolean {
        val module = module() ?: return false
        if (!timer.delay(module.lootDelay)) return false
        if (!InventoryActionLock.canAct(module)) return false

        val smart = isSmartMode()
        for (i in 0 until container.lowerChestInventory.sizeInventory) {
            val stack = container.lowerChestInventory.getStackInSlot(i) ?: continue
            if (smart && !ItemNeeds.isNeeded(stack)) continue
            mc.playerController.windowClick(container.windowId, i, 0, 1, player)
            timer.reset()
            InventoryActionLock.markAction(module)
            return true
        }
        return false
    }

    fun isEmpty(container: ContainerChest): Boolean {
        for (i in 0 until container.lowerChestInventory.sizeInventory) {
            if (container.lowerChestInventory.getStackInSlot(i) != null) return false
        }
        return true
    }

    fun hasNeeded(container: ContainerChest): Boolean {
        for (i in 0 until container.lowerChestInventory.sizeInventory) {
            val stack = container.lowerChestInventory.getStackInSlot(i) ?: continue
            if (ItemNeeds.isNeeded(stack)) return true
        }
        return false
    }

    fun shouldClose(container: ContainerChest): Boolean =
        isEmpty(container) || (isSmartMode() && !hasNeeded(container))
}
