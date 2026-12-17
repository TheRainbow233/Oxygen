package org.oxygen.module.modules.player

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.ItemNeeds
import org.oxygen.utils.other.ServerUtils
import org.oxygen.utils.timer.TimerUtil
import net.minecraft.inventory.ContainerChest

@ModuleInfo(name = "ChestStealer", category = Category.Player)
class ChestStealer : Module() {
    private val delay = setting(NumberValue("Delay", 80.0, 0.0, 1000.0, 10.0))
    private val onlyNeeded = setting(BooleanValue("OnlyNeeded", true))
    private val timer = TimerUtil()

    @EventTarget
    private fun onUpdate(event: UpdateEvent) {
        if (ServerUtils.isHypixelLobby()) return
        if (mc.thePlayer.openContainer != null && mc.thePlayer.openContainer is ContainerChest) {
            val container = mc.thePlayer.openContainer as ContainerChest
            val smart = isSmartMode()
            var i2 = 0
            while (i2 < container.lowerChestInventory.sizeInventory) {
                val stack = container.lowerChestInventory.getStackInSlot(i2)
                if (stack != null
                    && (!smart || ItemNeeds.isNeeded(stack))
                    && this.timer.delay(this.delay.value.toLong().toDouble())
                ) {
                    mc.playerController.windowClick(container.windowId, i2, 0, 1, mc.thePlayer)
                    this.timer.reset()
                }
                ++i2
            }
            if (isEmpty() || (smart && !hasNeeded(container))) {
                mc.thePlayer.closeScreen()
            }
        }
    }

    private fun isSmartMode(): Boolean = onlyNeeded.value && ItemNeeds.hasActiveConsumer()

    private fun hasNeeded(container: ContainerChest): Boolean {
        for (i in 0 until container.lowerChestInventory.sizeInventory) {
            val stack = container.lowerChestInventory.getStackInSlot(i) ?: continue
            if (ItemNeeds.isNeeded(stack)) return true
        }
        return false
    }

    private fun isEmpty(): Boolean {
        if (mc.thePlayer.openContainer != null && mc.thePlayer.openContainer is ContainerChest) {
            val container = mc.thePlayer.openContainer as ContainerChest
            var i2 = 0
            while (i2 < container.lowerChestInventory.sizeInventory) {
                val itemStack = container.lowerChestInventory.getStackInSlot(i2)
                if (itemStack?.item != null) {
                    return false
                }
                ++i2
            }
        }
        return true
    }
}
