package org.oxygen.module.modules.render

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ItemSetting
import org.oxygen.module.setting.ItemType
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import net.minecraft.block.Block
import net.minecraft.block.material.Material
import net.minecraft.init.Blocks
import net.minecraft.item.ItemBlock

@ModuleInfo(name = "Xray", category = Category.Render)
class Xray : Module() {

    private val mode by setting(
        ModeValue("Mode", "Semi", arrayOf("Semi", "Full"), onChanged = { markDirty() })
    )

    private val blocksSetting = setting(
        ItemSetting(
            "Blocks",
            ItemType.BLOCK,
            listOfNotNull(
                ItemSetting.stackForBlock(Blocks.diamond_ore),
                ItemSetting.stackForBlock(Blocks.gold_ore),
                ItemSetting.stackForBlock(Blocks.iron_ore),
                ItemSetting.stackForBlock(Blocks.emerald_ore),
                ItemSetting.stackForBlock(Blocks.lapis_ore),
                ItemSetting.stackForBlock(Blocks.redstone_ore),
                ItemSetting.stackForBlock(Blocks.quartz_ore),
                ItemSetting.stackForBlock(Blocks.bed)
            ),
            onChanged = {
                rebuildTargets()
                markDirty()
            }
        )
    )

    private val opacity by setting(
        NumberValue(
            "Opacity", 0.35, 0.05, 0.95, 0.05,
            Setting.Visibility { mode.equals("Semi", true) },
            onChanged = { markDirty() }
        )
    )

    private val showWater by setting(
        BooleanValue("Water", false, onChanged = { markDirty() })
    )

    private val showLava by setting(
        BooleanValue("Lava", false, onChanged = { markDirty() })
    )

    @Volatile
    private var targetBlocks: Set<Block> = emptySet()

    @Volatile
    private var dirty = true

    init {
        instance = this
        rebuildTargets()
    }

    override fun onEnable() {
        rebuildTargets()
        markDirty()
        rebuildNow()
    }

    override fun onDisable() {
        dirty = false
        rebuildNow()
    }

    @EventTarget
    private fun onUpdate(event: UpdateEvent) {
        if (dirty) {
            rebuildNow()
        }
    }

    private fun rebuildTargets() {
        val set = HashSet<Block>()
        for (stack in blocksSetting.value) {
            val item = stack.item
            if (item is ItemBlock && item.block !== Blocks.air) {
                set.add(item.block)
            }
        }
        targetBlocks = set
    }

    private fun markDirty() {
        dirty = true
    }

    private fun rebuildNow() {
        dirty = false
        if (!inGame) return
        mc.addScheduledTask {
            if (inGame) {
                mc.renderGlobal.loadRenderers()
            }
        }
    }

    private fun isTarget(block: Block?): Boolean {
        if (block == null) return false
        if (targetBlocks.contains(block)) return true
        val material = block.material
        if (showWater && material === Material.water) return true
        if (showLava && material === Material.lava) return true
        return false
    }

    companion object {
        @Volatile
        private var instance: Xray? = null

        private val currentVisible = ThreadLocal<Boolean>()

        @JvmStatic
        fun isActive(): Boolean = instance?.toggle == true

        @JvmStatic
        fun isFull(): Boolean {
            val x = instance ?: return false
            return x.toggle && x.mode.equals("Full", true)
        }

        @JvmStatic
        fun isSemiEnabled(): Boolean {
            val x = instance ?: return false
            return x.toggle && x.mode.equals("Semi", true)
        }

        @JvmStatic
        fun isVisible(block: Block?): Boolean = instance?.isTarget(block) == true

        @JvmStatic
        fun isHiddenLiquid(block: Block?): Boolean {
            val x = instance ?: return false
            if (block == null) return false
            val material = block.material
            if (material === Material.water && !x.showWater) return true
            if (material === Material.lava && !x.showLava) return true
            return false
        }

        @JvmStatic
        fun getOpacityAlpha(): Int {
            val x = instance ?: return 255
            return (x.opacity.coerceIn(0.0, 1.0) * 255.0).toInt().coerceIn(0, 255)
        }

        @JvmStatic
        fun setCurrentBlockVisible(visible: Boolean) {
            currentVisible.set(visible)
        }

        @JvmStatic
        fun isCurrentBlockVisible(): Boolean = currentVisible.get() != false
    }
}
