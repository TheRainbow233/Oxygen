package org.oxygen.module.modules.combat

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.utils.InvUtils
import org.oxygen.utils.InventoryActionLock
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.client.gui.inventory.GuiContainer
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword

@ModuleInfo(name = "AutoSword", category = Category.Combat)
class AutoSword : Module() {

    private val autoSet = setting(BooleanValue("AutoSet", false))
    private val timer = DelayTimer()

    @EventTarget
    fun onTick(event: UpdateEvent) {
        if (player == null)
            return

        if (this.mc.currentScreen is GuiContainer)
            return

        if (!this.timer.hasPassed(200.0))
            return

        if (!InventoryActionLock.canAct(this))
            return

        val slot = if (autoSet.value) {
            val current = InvUtils.getItemBySlot(0)
            getBestSword(getScoreForSword(current), 0)
        } else {
            if (InvUtils.getCurrentItem().item !is ItemSword)
                return
            val currentSlot = this.mc.thePlayer.inventory.currentItem
            getBestSword(getScoreForSword(InvUtils.getCurrentItem()), currentSlot)
        }

        if (slot == -1)
            return

        val target = if (autoSet.value) 0 else this.mc.thePlayer.inventory.currentItem
        this.swap(slot, target)
        this.timer.reset()
        InventoryActionLock.markAction(this)
    }

    fun getBestSword(minimum: Double, excludeSlot: Int = -1): Int {
        var bestSlot = -1
        var bestScore = minimum
        for (i in 0..35) {
            if (i == excludeSlot)
                continue

            val itemStack = this.mc.thePlayer.inventory.mainInventory[i] ?: continue
            if (itemStack.item !is ItemSword)
                continue
            val score = swordScore(itemStack)
            if (score > bestScore) {
                bestScore = score
                bestSlot = i
            }
        }
        return bestSlot
    }

    fun getScoreForSword(itemStack: ItemStack): Double = swordScore(itemStack)

    fun swap(from: Int, to: Int) {
        var from = from
        if (from <= 8) {
            from += 36
        }

        this.mc.playerController.windowClick(
            this.mc.thePlayer.inventoryContainer.windowId,
            from,
            to,
            2,
            this.mc.thePlayer
        )
    }

    companion object {
        @JvmStatic
        fun swordScore(itemStack: ItemStack?): Double {
            if (itemStack == null || itemStack.item !is ItemSword) return 0.0

            val itemSword = itemStack.item as ItemSword
            var result = 1.0

            result += itemSword.damageVsEntity.toDouble()
            result += 1.25 * EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, itemStack)
            result += 0.5 * EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, itemStack)

            return result
        }
    }
}
