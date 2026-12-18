package org.oxygen.module.modules.player

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.modules.combat.AutoSword
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ItemSetting
import org.oxygen.module.setting.ItemType
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.InvUtils
import org.oxygen.utils.InventoryActionLock
import net.minecraft.client.gui.GuiChat
import net.minecraft.client.gui.inventory.GuiInventory
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.init.Blocks
import net.minecraft.init.Items
import net.minecraft.item.Item
import net.minecraft.item.ItemAppleGold
import net.minecraft.item.ItemArmor
import net.minecraft.item.ItemAxe
import net.minecraft.item.ItemBlock
import net.minecraft.item.ItemBow
import net.minecraft.item.ItemBucketMilk
import net.minecraft.item.ItemFishingRod
import net.minecraft.item.ItemFood
import net.minecraft.item.ItemGlassBottle
import net.minecraft.item.ItemPickaxe
import net.minecraft.item.ItemPotion
import net.minecraft.item.ItemRecord
import net.minecraft.item.ItemSpade
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword
import net.minecraft.item.ItemTool
import net.minecraft.network.play.client.C0DPacketCloseWindow
import net.minecraft.network.play.client.C16PacketClientStatus
import net.minecraft.potion.Potion
import java.util.Locale
import java.util.Random

@ModuleInfo(name = "InvManager", category = Category.Player)
class InvManager : Module() {

    companion object {
        @JvmStatic
        var isCleaning = false
            private set

    }

    private val blockBlacklist = setting(
        ItemSetting(
            "BlockBlacklist", ItemType.BLOCK,
            listOf(
                ItemStack(Blocks.tnt), ItemStack(Blocks.chest), ItemStack(Blocks.trapped_chest),
                ItemStack(Blocks.ender_chest), ItemStack(Blocks.furnace), ItemStack(Blocks.crafting_table),
                ItemStack(Blocks.anvil), ItemStack(Blocks.enchanting_table), ItemStack(Blocks.beacon),
                ItemStack(Blocks.noteblock), ItemStack(Blocks.jukebox), ItemStack(Blocks.dispenser),
                ItemStack(Blocks.dropper), ItemStack(Blocks.hopper)
            )
        )
    )

    private val autoDisable by setting(BooleanValue("AutoDisable", true))
    private val inventoryOnly by setting(BooleanValue("InventoryOnly", false))

    private val cleanSpawnEgg by setting(BooleanValue("SpawnEgg", true))
    private val cleanArchery by setting(BooleanValue("Archery", true))
    private val cleanTools by setting(BooleanValue("Tools", true))
    private val cleanFood by setting(BooleanValue("Food", true))
    private val cleanRod by setting(BooleanValue("FishingRod", true))

    private val potCap by setting(NumberValue("PotCap", 1.0, 1.0, 45.0, 1.0))
    private val blockCap by setting(NumberValue("BlockCap", 128.0, 0.0, 1728.0, 8.0))

    private val random = Random()
    private var firstEnable = false
    private var pendingDisable = false

    override fun onEnable() {
        isCleaning = false
        pendingDisable = false
        firstEnable = autoDisable
    }

    override fun onDisable() {
        isCleaning = false
        pendingDisable = false
        InventoryActionLock.clearOwner(this)
    }

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        if (pendingDisable) {
            pendingDisable = false
            toggle = false
            return
        }
        val player = this.player ?: return
        if (!inWorld) return
        if (!player.capabilities.allowEdit) return
        if (player.capabilities.isCreativeMode) return
        if (player.openContainer !== player.inventoryContainer) {
            isCleaning = false
            return
        }

        val inInventory = mc.currentScreen is GuiInventory
        val canClean = (!inventoryOnly && (mc.currentScreen == null || mc.currentScreen is GuiChat)) || inInventory
        if (!canClean) {
            isCleaning = false
            return
        }
        if (random.nextInt(2) != 0) return

        for (i in 9 until 45) {
            val slot = player.inventoryContainer.getSlot(i)
            if (slot.hasStack) {
                val stack = slot.stack
                if (isBad(stack) && stack !== player.heldItem) {
                    if (!InventoryActionLock.canAct(this)) return
                    if (!isCleaning) {
                        isCleaning = true
                        if (!inInventory) {
                            player.sendQueue.addToSendQueue(
                                C16PacketClientStatus(C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT)
                            )
                        }
                    }
                    mc.playerController.windowClick(
                        player.inventoryContainer.windowId, i, 1, 4, player
                    )
                    InventoryActionLock.markAction(this)
                    firstEnable = false
                    return
                }
            }
            if (i == 44 && (isCleaning || firstEnable)) {
                isCleaning = false
                if (!inInventory) {
                    player.sendQueue.addToSendQueue(C0DPacketCloseWindow(player.inventoryContainer.windowId))
                }
                if (autoDisable) pendingDisable = true
                return
            }
        }
    }

    fun isNeeded(stack: ItemStack): Boolean = !isBad(stack)

    private fun isBad(stack: ItemStack): Boolean {
        val item = stack.item

        if (item is ItemSword) {
            var count = 0
            var best: ItemStack? = null
            var bestScore = -1.0
            var bestRank = Int.MAX_VALUE
            for (i in 9 until 45) {
                val slot = mc.thePlayer.inventoryContainer.getSlot(i)
                if (!slot.hasStack) continue
                val other = slot.stack
                if (other.item !is ItemSword) continue
                ++count
                val score = AutoSword.swordScore(other)
                val rank = keepRank(i, other)
                if (score > bestScore || (score == bestScore && rank < bestRank)) {
                    bestScore = score
                    bestRank = rank
                    best = other
                }
            }
            if (count > 1 && best != null) {
                val score = AutoSword.swordScore(stack)
                return score < bestScore || (score == bestScore && stack !== best)
            }
            return false
        }

        if (item is ItemPotion) {
            var count = 0
            for (i in 9 until 45) {
                val slot = mc.thePlayer.inventoryContainer.getSlot(i)
                if (!slot.hasStack) continue
                val other = slot.stack
                if (other.item !is ItemPotion) continue
                if (colorOf(other) == colorOf(stack)) ++count
            }
            if (count > potCap) return true
        }

        if (item is ItemTool) {
            return cleanTools && isWorstTool(stack)
        }

        if (item is ItemArmor) {
            return !betterThanWorn(stack) && !canEquip(stack)
        }

        if (item is ItemRecord) return true

        if (item is ItemFishingRod) {
            if (!cleanRod) return false
            var count = 0
            var best: ItemStack? = null
            var bestScore = -1f
            var bestDurability = -1f
            var bestRank = Int.MAX_VALUE
            for (i in 9 until 45) {
                val slot = mc.thePlayer.inventoryContainer.getSlot(i)
                if (!slot.hasStack) continue
                val other = slot.stack
                if (other.item !is ItemFishingRod) continue
                ++count
                val score = fishingRodScore(other)
                val durability = InvUtils.getDurabilityRatio(other)
                val rank = keepRank(i, other)
                if (score > bestScore ||
                    (score == bestScore && durability > bestDurability) ||
                    (score == bestScore && durability == bestDurability && rank < bestRank)
                ) {
                    bestScore = score
                    bestDurability = durability
                    bestRank = rank
                    best = other
                }
            }
            if (count > 1 && best != null) {
                val score = fishingRodScore(stack)
                val durability = InvUtils.getDurabilityRatio(stack)
                return score < bestScore ||
                        (score == bestScore && durability < bestDurability) ||
                        (score == bestScore && durability == bestDurability && stack !== best)
            }
            return false
        }

        if (item === Items.spawn_egg && cleanSpawnEgg) return true

        val name = item.unlocalizedName.lowercase(Locale.ROOT)
        return name.contains("tnt") ||
                name.contains("stick") ||
                name.contains("rod") ||
                name.contains("egg") ||
                name.contains("string") ||
                name.contains("flint") ||
                name.contains("compass") ||
                name.contains("feather") ||
                name.contains("bucket") ||
                (name.contains("chest") && !stack.displayName.lowercase(Locale.ROOT).contains("collect")) ||
                name.contains("snow") ||
                name.contains("enchant") ||
                name.contains("exp") ||
                name.contains("shears") ||
                name.contains("anvil") ||
                name.contains("torch") ||
                name.contains("seeds") ||
                name.contains("leather") ||
                item is ItemBucketMilk ||
                item is ItemGlassBottle ||
                name.contains("piston") ||
                (name.contains("potion") && isBadPotion(stack)) ||
                (item is ItemBlock && blockCount() > blockCap) ||
                (item is ItemFood && cleanFood && item !is ItemAppleGold) ||
                ((item is ItemBow || name.contains("arrow")) && cleanArchery)
    }

    private fun isWorstTool(stack: ItemStack): Boolean {
        val item = stack.item
        val match: (Item) -> Boolean = when (item) {
            is ItemPickaxe -> { other -> other is ItemPickaxe }
            is ItemAxe -> { other -> other is ItemAxe }
            is ItemSpade -> { other -> other is ItemSpade }
            else -> return false
        }
        var count = 0
        var best: ItemStack? = null
        var bestScore = -1.0f
        for (i in 9 until 45) {
            val slot = mc.thePlayer.inventoryContainer.getSlot(i)
            if (!slot.hasStack) continue
            val other = slot.stack
            if (!match(other.item)) continue
            ++count
            val score = efficiency(other)
            if (score > bestScore) {
                bestScore = score
                best = other
            }
        }
        val score = efficiency(stack)
        return count > 1 && (score < bestScore || (score == bestScore && stack !== best))
    }

    private fun efficiency(stack: ItemStack): Float {
        val item = stack.item
        if (item !is ItemTool) return -1.0f
        return InvUtils.getToolEffect(stack)
    }

    private fun fishingRodScore(stack: ItemStack): Float {
        var score = 0f
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.luckOfTheSea.effectId, stack) * 2f
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.lure.effectId, stack) * 1.5f
        score += EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) * 0.5f
        return score
    }

    private fun keepRank(containerSlot: Int, stack: ItemStack): Int {
        if (stack === mc.thePlayer.heldItem) return 0
        if (containerSlot == 36) return 1
        if (containerSlot >= 36) return 2
        return 3
    }

    private fun colorOf(stack: ItemStack): Int {
        val item = stack.item
        if (item !is ItemPotion) return -1
        return item.getColorFromDamage(stack.metadata)
    }

    private fun isBadPotion(stack: ItemStack): Boolean {
        val item = stack.item
        if (item !is ItemPotion) return false
        if (!ItemPotion.isSplash(stack.metadata)) return false
        for (effect in item.getEffects(stack)) {
            val id = effect.potionID
            if (id == Potion.poison.id || id == Potion.harm.id ||
                id == Potion.moveSlowdown.id || id == Potion.weakness.id
            ) {
                return true
            }
        }
        return false
    }

    private fun wornArmor(stack: ItemStack): ItemStack? {
        val item = stack.item
        if (item !is ItemArmor) return null
        return mc.thePlayer.getEquipmentInSlot(4 - item.armorType)
    }

    private fun betterThanWorn(stack: ItemStack): Boolean {
        val current = wornArmor(stack) ?: return false
        return InvUtils.getArmorScore(stack) > InvUtils.getArmorScore(current)
    }

    private fun canEquip(stack: ItemStack): Boolean {
        if (stack.item !is ItemArmor) return false
        return wornArmor(stack) == null
    }

    private fun blockCount(): Int {
        var total = 0
        for (i in 9 until 45) {
            val slot = mc.thePlayer.inventoryContainer.getSlot(i)
            if (!slot.hasStack) continue
            val item = slot.stack.item
            if (item is ItemBlock && !blockBlacklist.containsBlock(item.block)) {
                total += slot.stack.stackSize
            }
        }
        return total
    }
}
