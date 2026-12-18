package org.oxygen.utils

import net.minecraft.client.Minecraft
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.init.Blocks
import net.minecraft.item.*
import java.util.*

object InvUtils {
    private val mc: Minecraft = Minecraft.getMinecraft()

    fun findEmptySlot(): Int {
        for (i in 0..7) {
            if (mc.thePlayer.inventory.mainInventory[i] == null) return i
        }

        return mc.thePlayer.inventory.currentItem + (if (mc.thePlayer.inventory.getCurrentItem() == null) 0 else (if (mc.thePlayer.inventory.currentItem < 8) 4 else -1))
    }

    // TODO: AutoPot refill always put potions on slot 1, bugs here?
    fun findEmptySlot(priority: Int): Int {
        if (mc.thePlayer.inventory.mainInventory[priority] == null) return priority

        return findEmptySlot()
    }

    fun swapShift(slot: Int) {
        mc.playerController.windowClick(
            mc.thePlayer.inventoryContainer.windowId, slot, 0, 1,
            mc.thePlayer
        )
    }

    fun swap(slot: Int, hotbarNum: Int) {
        mc.playerController.windowClick(
            mc.thePlayer.inventoryContainer.windowId, slot, hotbarNum, 2,
            mc.thePlayer
        )
    }

    fun isFull(): Boolean {
        return mc.thePlayer.inventory.mainInventory.none { it == null }
    }

    fun armorSlotToNormalSlot(armorSlot: Int): Int {
        return 8 - armorSlot
    }

    fun block() {
        mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, mc.thePlayer.inventory.getCurrentItem())
    }

    fun getCurrentItem(): ItemStack {
        return mc.thePlayer.currentEquippedItem ?: ItemStack(Blocks.air)
    }

    fun getItemBySlot(slot: Int): ItemStack {
        return mc.thePlayer.inventory.mainInventory[slot] ?: ItemStack(Blocks.air)
    }

    val hotbarContent: MutableList<ItemStack>
        get() {
            val result: MutableList<ItemStack> = ArrayList<ItemStack>()
            result.addAll(listOf<ItemStack>(*mc.thePlayer.inventory.mainInventory).subList(0, 9))
            return result
        }

    val allInventoryContent: MutableList<ItemStack>
        get() {
            val result: MutableList<ItemStack> = ArrayList<ItemStack>()
            result.addAll(listOf<ItemStack>(*mc.thePlayer.inventory.mainInventory).subList(0, 35))
            for (i in 0..3) {
                result.add(mc.thePlayer.inventory.armorItemInSlot(i))
            }
            return result
        }

    val inventoryContent: MutableList<ItemStack>
        get() {
            val result = ArrayList<ItemStack>()
            result.addAll(listOf<ItemStack>(*mc.thePlayer.inventory.mainInventory).subList(9, 35))
            return result
        }

    val emptySlotInHotbar: Int
        get() {
            for (i in 0..8) {
                if (mc.thePlayer.inventory.mainInventory[i] == null) return i
            }
            return -1
        }

    const val ARMOR_DURABILITY_THRESHOLD = 0.15f

    fun getArmorScore(itemStack: ItemStack?): Float {
        if (itemStack == null || itemStack.item !is ItemArmor) return -1f

        val itemArmor = itemStack.item as ItemArmor
        var score = 0f

        score += itemArmor.damageReduceAmount.toFloat()

        if (EnchantmentHelper.getEnchantments(itemStack).isEmpty()) score -= 0.1.toFloat()

        val protection = EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, itemStack)

        score += (protection * 0.2).toFloat()

        val durability = getDurabilityRatio(itemStack)
        if (durability < ARMOR_DURABILITY_THRESHOLD) {
            score *= durability / ARMOR_DURABILITY_THRESHOLD
        }

        return score
    }

    fun getDurabilityRatio(itemStack: ItemStack?): Float {
        if (itemStack == null || !itemStack.isItemStackDamageable()) return 1f
        val maxDamage = itemStack.maxDamage
        if (maxDamage <= 0) return 1f
        return ((maxDamage - itemStack.itemDamage).coerceAtLeast(0)).toFloat() / maxDamage
    }

    fun hasWeapon(): Boolean {
        if (mc.thePlayer.inventory.getCurrentItem() != null) return false

        return (mc.thePlayer.inventory.getCurrentItem()
            .getItem() is ItemAxe) || (mc.thePlayer.inventory.getCurrentItem().getItem() is ItemSword)
    }

    val isHeldingSword: Boolean
        get() = mc.thePlayer.getHeldItem() != null && mc.thePlayer.getHeldItem().getItem() is ItemSword
    var pickaxeSlot: Int = 37
    var axeSlot: Int = 38
    var shovelSlot: Int = 39

    val bestPickaxe: Unit
        get() {
            for (i in 9..44) {
                if (mc.thePlayer.inventoryContainer.getSlot(i).hasStack) {
                    val `is` = mc.thePlayer.inventoryContainer.getSlot(i).stack

                    if (isBestPickaxe(`is`) && pickaxeSlot != i) {
                        if (!isBestWeapon(`is`)) if (!mc.thePlayer.inventoryContainer.getSlot(pickaxeSlot)
                                .hasStack
                        ) {
                            swap(i, pickaxeSlot - 36)
                        } else if (!isBestPickaxe(mc.thePlayer.inventoryContainer.getSlot(pickaxeSlot).stack)) {
                            swap(i, pickaxeSlot - 36)
                        }
                    }
                }
            }
        }

    val bestShovel: Unit
        get() {
            for (i in 9..44) {
                if (mc.thePlayer.inventoryContainer.getSlot(i).hasStack) {
                    val `is` = mc.thePlayer.inventoryContainer.getSlot(i).stack

                    if (isBestShovel(`is`) && shovelSlot != i) {
                        if (!isBestWeapon(`is`)) if (!mc.thePlayer.inventoryContainer.getSlot(shovelSlot)
                                .hasStack
                        ) {
                            swap(i, shovelSlot - 36)
                        } else if (!isBestShovel(mc.thePlayer.inventoryContainer.getSlot(shovelSlot).stack)) {
                            swap(i, shovelSlot - 36)
                        }
                    }
                }
            }
        }

    val bestAxe: Unit
        get() {
            for (i in 9..44) {
                if (mc.thePlayer.inventoryContainer.getSlot(i).hasStack) {
                    val stack = mc.thePlayer.inventoryContainer.getSlot(i).stack

                    if (isBestAxe(stack) && axeSlot != i) {
                        if (!isBestWeapon(stack)) {
                            if (!mc.thePlayer.inventoryContainer.getSlot(axeSlot).hasStack) {
                                swap(i, axeSlot - 36)
                            } else if (!isBestAxe(mc.thePlayer.inventoryContainer.getSlot(axeSlot).stack)) {
                                swap(i, axeSlot - 36)
                            }
                        }
                    }
                }
            }
        }

    fun isBestPickaxe(stack: ItemStack): Boolean {
        val item = stack.item
        if (item !is ItemPickaxe) return false
        val value = getToolEffect(stack)
        for (i in 9..44) {
            if (mc.thePlayer.inventoryContainer.getSlot(i).hasStack) {
                val stack = mc.thePlayer.inventoryContainer.getSlot(i).stack
                if (getToolEffect(stack) > value && stack.item is ItemPickaxe) {
                    return false
                }
            }
        }
        return true
    }

    fun isBestShovel(stack: ItemStack): Boolean {
        val item = stack.item
        if (item !is ItemSpade) return false
        val value = getToolEffect(stack)
        for (i in 9..44) {
            if (mc.thePlayer.inventoryContainer.getSlot(i).hasStack) {
                val stack = mc.thePlayer.inventoryContainer.getSlot(i).stack
                if (getToolEffect(stack) > value && stack.item is ItemSpade) {
                    return false
                }
            }
        }
        return true
    }

    fun isBestAxe(stack: ItemStack): Boolean {
        val item = stack.item
        if (item !is ItemAxe) return false
        val value = getToolEffect(stack)
        for (i in 9..44) {
            if (mc.thePlayer.inventoryContainer.getSlot(i).hasStack) {
                val stack = mc.thePlayer.inventoryContainer.getSlot(i).stack
                if (getToolEffect(stack) > value && stack.item is ItemAxe && !isBestWeapon(stack)) {
                    return false
                }
            }
        }
        return true
    }

    fun getToolEffect(stack: ItemStack): Float {
        val item = stack.item
        if (item !is ItemTool) return 0f
        val name = item.unlocalizedName
        var value = 1f
        if (item is ItemPickaxe) {
            value = item.getStrVsBlock(stack, Blocks.stone)
            if (name.lowercase(Locale.getDefault()).contains("gold")) {
                value -= 5f
            }
        } else if (item is ItemSpade) {
            value = item.getStrVsBlock(stack, Blocks.dirt)
            if (name.lowercase(Locale.getDefault()).contains("gold")) {
                value -= 5f
            }
        } else if (item is ItemAxe) {
            value = item.getStrVsBlock(stack, Blocks.log)
            if (name.lowercase(Locale.getDefault()).contains("gold")) {
                value -= 5f
            }
        } else return 1f
        value += (EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack) * 0.0075).toFloat()
        value += (EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 100.0).toFloat()
        return value
    }

    fun isBestWeapon(stack: ItemStack): Boolean {
        val damage = getDamage(stack)
        for (i in 9..44) {
            if (mc.thePlayer.inventoryContainer.getSlot(i).hasStack) {
                val stack = mc.thePlayer.inventoryContainer.getSlot(i).stack
                if (getDamage(stack) > damage && (stack.item is ItemSword)) return false
            }
        }
        return (stack.item is ItemSword)
    }

    fun getDamage(stack: ItemStack): Float {
        var damage = 0f
        val item = stack.item
        if (item is ItemTool) {
            damage += item.damageVsEntity
        }
        if (item is ItemSword) {
            damage += item.damageVsEntity
        }
        damage += (EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) * 1.25f
                + EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack) * 0.01f)
        return damage
    }

    fun isItemEmpty(item: Item?): Boolean {
        return item == null || Item.getIdFromItem(item) == 0
    }

    fun findAutoBlockBlock(): Int {
        for (i in 36..44) {
            val itemStack = mc.thePlayer.inventoryContainer.getSlot(i).stack

            if (itemStack != null && itemStack.getItem() is ItemBlock && itemStack.stackSize > 0) {
                val itemBlock = itemStack.getItem() as ItemBlock
                val block = itemBlock.getBlock()

                if (block.isFullCube() ) return i
            }
        }

        for (i in 36..44) {
            val itemStack = mc.thePlayer.inventoryContainer.getSlot(i).stack

            if (itemStack != null && itemStack.item is ItemBlock && itemStack.stackSize > 0) {
                val itemBlock = itemStack.item as ItemBlock
                val block = itemBlock.getBlock()

                return i
            }
        }

        return -1
    }
}
