package org.oxygen.module.modules.player

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.InvUtils
import org.oxygen.utils.InventoryActionLock
import org.oxygen.utils.other.ServerUtils
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.client.gui.inventory.GuiInventory
import net.minecraft.inventory.ContainerChest
import net.minecraft.item.ItemArmor
import net.minecraft.item.ItemStack
import java.util.*

@ModuleInfo(name = "AutoArmor", category = Category.Combat)
class AutoArmor : Module() {

    var lastDelay: Long = 0
    var timer: DelayTimer = DelayTimer()
    private val delay by setting(NumberValue("Delay", 150.0, 100.0, 500.0, 50.0))
    private val checkInv by setting(BooleanValue("OnlyInv", false))

    val isWearing: Boolean
        get() = !timer.isDelayComplete(200.0)

    @EventTarget
    fun onTick(event: UpdateEvent?) {
        if (player == null || ServerUtils.isHypixelLobby()) return
        if (checkInv) {
            if (mc.currentScreen !is GuiInventory) return
        }

        if (mc.thePlayer.openContainer != null) {
            if (mc.thePlayer.openContainer is ContainerChest) {
                return
            }
        }

        if (!timer.hasPassed(lastDelay.toDouble())) return

        if (mc.thePlayer.capabilities.isCreativeMode) {
            timer.reset()
            return
        }

        if (!InventoryActionLock.canAct(this)) return

        lastDelay = (delay + getRandomDoubleInRange(-50.0, 150.0)).toLong()

        var slot: Int

        for (armorType in ArmorType.values()) {
            if ((this.findArmor(
                    armorType,
                    InvUtils.getArmorScore(mc.thePlayer.inventory.armorItemInSlot(armorType.ordinal))
                ).also { slot = it }) != -1
            ) {
                isDone = false
                if (mc.thePlayer.inventory.armorItemInSlot(armorType.ordinal) != null) {
                    dropArmor(armorType.ordinal)
                    timer.reset()
                    InventoryActionLock.markAction(this)
                    return
                }
                warmArmor(slot)
                timer.reset()
                InventoryActionLock.markAction(this)
                return
            } else {
                isDone = true
            }
        }
    }

    private fun findArmor(armorType: ArmorType, minimum: Float): Int {
        var best = 0f
        var result = -1

        for (i in mc.thePlayer.inventory.mainInventory.indices) {
            val itemStack = mc.thePlayer.inventory.mainInventory[i]
            if (InvUtils.getArmorScore(itemStack) < 0 || InvUtils.getArmorScore(itemStack) <= minimum || InvUtils.getArmorScore(
                    itemStack
                ) < best || !isValid(armorType, itemStack)
            ) continue

            best = InvUtils.getArmorScore(itemStack)
            result = i
        }

        return result
    }

    private fun getRandomDoubleInRange(minDouble: Double, maxDouble: Double): Double {
        return if (minDouble >= maxDouble) minDouble else Random().nextDouble() * (maxDouble - minDouble) + minDouble
    }

    private fun isValid(type: ArmorType, itemStack: ItemStack): Boolean {
        if (itemStack.item !is ItemArmor) return false

        val armor = itemStack.item as ItemArmor

        if (type == ArmorType.HELMET && armor.armorType == 0) return true

        if (type == ArmorType.CHEST_PLATE && armor.armorType == 1) return true

        if (type == ArmorType.LEGGINGS && armor.armorType == 2) return true

        if (type == ArmorType.BOOTS && armor.armorType == 3) return true

        return false
    }

    private fun warmArmor(slot_In: Int) {
        if (slot_In in 0..8) {
            clickSlot(slot_In + 36, 0, true)
        } else {
            clickSlot(slot_In, 0, true)
        }
    }

    private fun clickSlot(slot: Int, mouseButton: Int, shiftClick: Boolean) {
        this.mc.playerController.windowClick(
            this.mc.thePlayer.inventoryContainer.windowId, slot, mouseButton,
            if (shiftClick) 1 else 0, this.mc.thePlayer
        )
    }

    private fun dropArmor(armorSlot: Int) {
        val slot = InvUtils.armorSlotToNormalSlot(armorSlot)
        if (!InvUtils.isFull()) {
            this.clickSlot(slot, 0, true)
        } else {
            this.mc.playerController.windowClick(
                this.mc.thePlayer.inventoryContainer.windowId, slot, 1, 4,
                this.mc.thePlayer
            )
        }
    }

    companion object {
        var isDone: Boolean = false
    }
}

internal enum class ArmorType {
    BOOTS, LEGGINGS, CHEST_PLATE, HELMET
}
