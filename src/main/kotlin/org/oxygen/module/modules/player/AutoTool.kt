package org.oxygen.module.modules.player

import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.utils.other.ServerUtils
import net.minecraft.util.BlockPos

@ModuleInfo(name = "AutoTool", category = Category.Player)
class AutoTool : Module() {
    @EventTarget
    fun onEvent(event: UpdateEvent) {
        if (ServerUtils.isHypixelLobby()) return
        if (mc.gameSettings.keyBindAttack.isKeyDown && mc.objectMouseOver != null) {
            val pos = mc.objectMouseOver.blockPos ?: return
            updateTool(pos)
        }
    }

    private fun updateTool(pos: BlockPos) {
        val block = mc.theWorld.getBlockState(pos).block
        var strength = 1.0f
        var bestItemIndex = -1
        for (i in 0..8) {
            val itemStack = mc.thePlayer.inventory.mainInventory[i]
            if (itemStack != null && itemStack.getStrVsBlock(block) > strength) {
                strength = itemStack.getStrVsBlock(block)
                bestItemIndex = i
            }
        }
        if (bestItemIndex != -1) {
            mc.thePlayer.inventory.currentItem = bestItemIndex
        }
    }
}