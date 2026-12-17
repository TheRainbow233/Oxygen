package org.oxygen.utils

import org.oxygen.Oxygen
import org.oxygen.module.modules.combat.AutoPot
import org.oxygen.module.modules.combat.AutoSword
import org.oxygen.module.modules.player.AutoArmor
import org.oxygen.module.modules.player.AutoTool
import org.oxygen.module.modules.player.InvManager
import net.minecraft.client.Minecraft
import net.minecraft.item.Item
import net.minecraft.item.ItemArmor
import net.minecraft.item.ItemAxe
import net.minecraft.item.ItemPickaxe
import net.minecraft.item.ItemPotion
import net.minecraft.item.ItemSpade
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword
import net.minecraft.item.ItemTool

object ItemNeeds {

    private val mc: Minecraft get() = Minecraft.getMinecraft()

    fun hasActiveConsumer(): Boolean {
        val mm = Oxygen.moduleManager
        return mm.getModule(AutoSword::class.java)?.toggle == true ||
                mm.getModule(AutoArmor::class.java)?.toggle == true ||
                mm.getModule(InvManager::class.java)?.toggle == true ||
                mm.getModule(AutoTool::class.java)?.toggle == true ||
                mm.getModule(AutoPot::class.java)?.toggle == true
    }

    fun isNeeded(stack: ItemStack): Boolean {
        val player = MinecraftWrapper.player ?: return false
        val mm = Oxygen.moduleManager
        val item = stack.item

        val autoSword = mm.getModule(AutoSword::class.java)
        if (item is ItemSword && autoSword?.toggle == true) {
            val asword = autoSword as AutoSword
            var best = 0.0
            for (i in 0..35) {
                val inv = player.inventory.mainInventory[i] ?: continue
                if (inv.item is ItemSword) best = maxOf(best, asword.getScoreForSword(inv))
            }
            if (asword.getScoreForSword(stack) > best) return true
        }

        val autoArmor = mm.getModule(AutoArmor::class.java)
        if (item is ItemArmor && autoArmor?.toggle == true) {
            val worn = player.inventory.armorItemInSlot(3 - item.armorType)
            if (InvUtils.getArmorScore(stack) > InvUtils.getArmorScore(worn)) return true
        }

        val autoTool = mm.getModule(AutoTool::class.java)
        if (item is ItemTool && autoTool?.toggle == true) {
            val effect = InvUtils.getToolEffect(stack)
            var best = 0f
            for (i in 0..35) {
                val inv = player.inventory.mainInventory[i] ?: continue
                if (sameToolType(inv.item, item)) best = maxOf(best, InvUtils.getToolEffect(inv))
            }
            if (effect > best) return true
        }

        val autoPot = mm.getModule(AutoPot::class.java)
        if (item is ItemPotion && autoPot?.toggle == true) {
            if ((autoPot as AutoPot).isNeededPotion(stack)) return true
        }

        val invManager = mm.getModule(InvManager::class.java)
        if (invManager?.toggle == true) {
            if ((invManager as InvManager).isNeeded(stack)) return true
        }

        return false
    }

    private fun sameToolType(a: Item?, b: Item?): Boolean = when (a) {
        is ItemPickaxe -> b is ItemPickaxe
        is ItemAxe -> b is ItemAxe
        is ItemSpade -> b is ItemSpade
        else -> false
    }
}
