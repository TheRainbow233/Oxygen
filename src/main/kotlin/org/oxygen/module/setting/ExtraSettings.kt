package org.oxygen.module.setting

import net.minecraft.block.Block
import net.minecraft.init.Blocks
import net.minecraft.item.Item
import net.minecraft.item.ItemBlock
import net.minecraft.item.ItemStack
import java.awt.Color

class TextSetting @JvmOverloads constructor(
    name: String,
    initialValue: String,
    val maxLength: Int = 256,
    visible: Visibility? = null,
    onChanged: ((String) -> Unit)? = null
) : Setting<String>(name, initialValue, visible, onChanged) {

    var value: String = checkedValue(initialValue)
        set(v) {
            val next = checkedValue(v)
            if (field == next) {
                return
            }
            field = next
            fireChanged(next)
        }

    override fun readValue(): String = value

    override fun writeValue(value: String) {
        this.value = value
    }

    override fun isValid(value: String): Boolean = value.length <= maxLength
}

class ColorSetting @JvmOverloads constructor(
    name: String,
    initialValue: Int,
    val allowAlpha: Boolean = true,
    visible: Visibility? = null,
    onChanged: ((Int) -> Unit)? = null
) : Setting<Int>(name, initialValue, visible, onChanged) {

    var value: Int = normalize(initialValue)
        set(v) {
            val next = checkedValue(normalize(v))
            if (field == next) {
                return
            }
            field = next
            fireChanged(next)
        }

    override fun readValue(): Int = value

    override fun writeValue(value: Int) {
        this.value = value
    }

    private fun normalize(color: Int): Int =
        if (allowAlpha) color else (color or 0xFF000000.toInt())

    val alpha: Int get() = (value ushr 24) and 0xFF
    val red: Int get() = (value shr 16) and 0xFF
    val green: Int get() = (value shr 8) and 0xFF
    val blue: Int get() = value and 0xFF
    val rgb: Int get() = value and 0xFFFFFF

    fun toAwtColor(): Color = Color(red, green, blue, alpha)
}

enum class ItemType {
    BLOCK,
    ITEM
}

class ItemSetting @JvmOverloads constructor(
    name: String,
    val type: ItemType,
    defaultValue: List<ItemStack> = emptyList(),
    visible: Visibility? = null,
    onChanged: ((List<ItemStack>) -> Unit)? = null
) : Setting<List<ItemStack>>(name, defaultValue.toList(), visible, onChanged) {

    var value: List<ItemStack> = defaultValue.filter { it.item != null }
        set(v) {
            val next = checkedValue(v.filter { it.item != null })
            if (field == next) {
                return
            }
            field = next
            fireChanged(next)
        }

    private var cachedBlockSource: List<ItemStack>? = null
    private var cachedBlocks: Set<Block> = emptySet()

    override fun readValue(): List<ItemStack> = value

    override fun writeValue(value: List<ItemStack>) {
        this.value = value
    }

    override fun isValid(value: List<ItemStack>): Boolean = value.all { it.item != null }

    fun contains(stack: ItemStack?): Boolean {
        if (stack == null || stack.item == null) return false
        return value.any { sameItem(it, stack) }
    }

    fun containsBlock(block: Block): Boolean {
        val stacks = value
        if (cachedBlockSource !== stacks) {
            val blocks = HashSet<Block>()
            for (stack in stacks) {
                val item = stack.item ?: continue
                if (item is ItemBlock) {
                    blocks.add(item.block)
                } else {
                    for (candidate in Block.blockRegistry) {
                        if (itemForBlock(candidate) === item) {
                            blocks.add(candidate)
                        }
                    }
                }
            }
            cachedBlockSource = stacks
            cachedBlocks = blocks
        }
        return cachedBlocks.contains(block)
    }

    fun add(stack: ItemStack) {
        if (contains(stack)) {
            return
        }
        val next = ArrayList<ItemStack>(value)
        next.add(stack)
        value = next
    }

    fun remove(stack: ItemStack) {
        if (!contains(stack)) {
            return
        }
        val next = ArrayList<ItemStack>(value)
        next.removeAll { sameItem(it, stack) }
        value = next
    }

    fun toggle(stack: ItemStack) {
        if (contains(stack)) {
            remove(stack)
        } else {
            add(stack)
        }
    }

    fun clear() {
        if (value.isNotEmpty()) {
            value = emptyList()
        }
    }

    companion object {
        private val EXCLUDED_BLOCKS = setOf(
            "minecraft:air", "minecraft:portal", "minecraft:end_portal",
            "minecraft:end_portal_frame", "minecraft:fire", "minecraft:piston_extension",
            "minecraft:moving_piston", "minecraft:water", "minecraft:flowing_water",
            "minecraft:lava", "minecraft:flowing_lava", "minecraft:barrier",
            "minecraft:command_block", "minecraft:repeating_command_block",
            "minecraft:chain_command_block", "minecraft:structure_block"
        )

        private val EXCLUDED_ITEMS = setOf(
            "minecraft:air"
        )

        private val cache = HashMap<ItemType, List<ItemStack>>()

        fun all(type: ItemType): List<ItemStack> {
            cache[type]?.let { return it }
            val list = ArrayList<ItemStack>()
            when (type) {
                ItemType.BLOCK -> {
                    for (block in Block.blockRegistry) {
                        if (block === Blocks.air) {
                            continue
                        }
                        val id = Block.blockRegistry.getNameForObject(block)?.toString() ?: continue
                        if (EXCLUDED_BLOCKS.contains(id)) {
                            continue
                        }
                        val item = itemForBlock(block) ?: continue
                        list.add(ItemStack(item))
                    }
                }
                ItemType.ITEM -> {
                    for (item in Item.itemRegistry) {
                        val id = Item.itemRegistry.getNameForObject(item)?.toString() ?: continue
                        if (EXCLUDED_ITEMS.contains(id)) {
                            continue
                        }
                        list.add(ItemStack(item))
                    }
                }
            }
            list.sortWith(compareBy({ displayName(it).lowercase() }, { idOf(it) ?: "" }))
            cache[type] = list
            return list
        }

        fun itemForBlock(block: Block): Item? {
            if (block === Blocks.air) return null
            Item.getItemFromBlock(block)?.let { return it }
            return try {
                val id = Block.blockRegistry.getNameForObject(block)?.toString() ?: return null
                Item.getByNameOrId(id)
            } catch (_: Throwable) {
                null
            }
        }

        fun stackForBlock(block: Block): ItemStack? = itemForBlock(block)?.let { ItemStack(it) }

        fun idOf(stack: ItemStack): String? =
            try {
                Item.itemRegistry.getNameForObject(stack.item)?.toString()
            } catch (_: Throwable) {
                null
            }

        fun byId(id: String, type: ItemType): ItemStack? {
            return try {
                when (type) {
                    ItemType.BLOCK -> {
                        val block = Block.getBlockFromName(id) ?: return null
                        val item = itemForBlock(block) ?: return null
                        ItemStack(item)
                    }
                    ItemType.ITEM -> {
                        val item = Item.getByNameOrId(id) ?: return null
                        ItemStack(item)
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }

        fun displayName(stack: ItemStack): String {
            val localized = try {
                stack.displayName
            } catch (_: Throwable) {
                null
            }
            if (!localized.isNullOrBlank() && !localized.startsWith("tile.") && !localized.startsWith("item.")) {
                return localized
            }
            val id = idOf(stack) ?: "unknown"
            return id.substringAfter(':').replace('_', ' ')
        }

        private fun sameItem(a: ItemStack, b: ItemStack): Boolean {
            val ai = a.item ?: return false
            val bi = b.item ?: return false
            return ai === bi && a.itemDamage == b.itemDamage
        }
    }
}
