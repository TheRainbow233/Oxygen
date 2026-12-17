package org.oxygen.module.modules.player

import org.oxygen.annotations.EventTarget
import net.minecraft.util.BlockPos
import net.minecraft.entity.player.EntityPlayer
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import net.minecraft.block.Block
import net.minecraft.block.BlockAir
import net.minecraft.client.settings.KeyBinding

@ModuleInfo(name = "Eagle", category = Category.Player)
class Eagle : Module() {
    private fun getBlock(pos: BlockPos): Block {
        return mc.theWorld.getBlockState(pos).block
    }

    private fun getBlockUnderPlayer(player: EntityPlayer): Block {
        return getBlock(BlockPos(player.posX, player.posY - 1.0, player.posZ))
    }

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        if (getBlockUnderPlayer(mc.thePlayer) is BlockAir) {
            if (mc.thePlayer.onGround) {
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.keyCode, true)
            }
        } else {
            if (mc.thePlayer.onGround) {
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.keyCode, false)
            }
        }
    }

    override fun onEnable() {
        mc.thePlayer.isSneaking = false
    }

    override fun onDisable() {
        KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.keyCode, false)
    }
}