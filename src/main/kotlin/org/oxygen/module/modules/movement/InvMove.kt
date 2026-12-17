package org.oxygen.module.modules.movement

import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.ModeValue
import net.minecraft.client.gui.GuiChat
import net.minecraft.client.settings.KeyBinding
import net.minecraft.item.Item
import net.minecraft.item.ItemFood
import net.minecraft.item.ItemSword
import net.minecraft.network.play.client.C09PacketHeldItemChange
import org.lwjgl.input.Keyboard

@ModuleInfo(name = "InvMove", category = Category.Movement)
class InvMove : Module() {

    val modeValue by setting(ModeValue("Mode", "Normal", arrayOf("Normal", "Hypixel")))

    private var isWalking = false

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        if (mc.currentScreen != null && mc.currentScreen !is GuiChat) {
            isWalking = true
            if (modeValue == "Hypixel") {
                try {
                    var i = 0
                    for (ii in 0 until 8) {
                        val stack = mc.thePlayer.inventory.getStackInSlot(i) ?: break
                        if ((stack.item !is ItemFood) && (stack.item !is ItemSword) && Item.getIdFromItem(stack.item) != 345) break
                        i++
                    }
                    if (i == 8 && Item.getIdFromItem(mc.thePlayer.inventory.getStackInSlot(8).item) == 345) i--
                    mc.thePlayer.sendQueue.addToSendQueue(C09PacketHeldItemChange(i))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            val moveKeys = arrayOf(
                mc.gameSettings.keyBindForward, mc.gameSettings.keyBindBack,
                mc.gameSettings.keyBindLeft, mc.gameSettings.keyBindRight, mc.gameSettings.keyBindJump,
                mc.gameSettings.keyBindSprint
            )
            for (bind in moveKeys) {
                KeyBinding.setKeyBindState(bind.keyCode, Keyboard.isKeyDown(bind.keyCode))
            }
        } else {
            if (isWalking) {
                if (modeValue == "Hypixel") {
                    mc.thePlayer.sendQueue.addToSendQueue(C09PacketHeldItemChange(mc.thePlayer.inventory.currentItem))
                }
                isWalking = false
            }
        }
    }

}
