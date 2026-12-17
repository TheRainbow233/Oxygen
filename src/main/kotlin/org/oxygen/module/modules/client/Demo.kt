package org.oxygen.module.modules.client

import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.ItemSetting
import org.oxygen.module.setting.ItemType
import org.oxygen.module.setting.ListSelectionMode
import org.oxygen.module.setting.ListValue
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ColorSetting
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.TextSetting
import net.minecraft.init.Blocks
import net.minecraft.init.Items
import net.minecraft.item.ItemStack

@ModuleInfo(name = "Demo", category = Category.ClientSetting)
class Demo : Module() {

    private val mode by setting(ModeValue("Mode", "Normal", arrayOf("Normal", "Advanced")))
    private val range by setting(NumberValue("Range", 4.2, 1.0, 8.0, 0.1))
    private val cps by setting(NumberValue("CPS", 12.0, 1.0, 20.0, 0.5))
    private val smartRange by setting(
        NumberValue("SmartRange", 3.0, 1.0, 6.0, 0.1, { mode.equals("Advanced", true) })
    )
    private val priority by setting(ModeValue("Priority", "Range", arrayOf("Range", "Health", "Angle", "Distance")))
    private val autoBlock by setting(BooleanValue("AutoBlock", true))
    private val targetBlocks by setting(
        ItemSetting(
            "Target Blocks", ItemType.BLOCK,
            listOf(ItemStack(Blocks.obsidian), ItemStack(Blocks.diamond_ore), ItemStack(Blocks.redstone_block))
        )
    )
    private val priorityItems by setting(
        ItemSetting(
            "Priority Items", ItemType.ITEM,
            listOf(ItemStack(Items.diamond_sword), ItemStack(Items.golden_apple), ItemStack(Items.ender_pearl))
        )
    )
    private val chatPrefix by setting(TextSetting("Chat Prefix", "[Oxygen] GG", 64))
    private val espColor by setting(ColorSetting("ESP Color", 0xFF6B8AF6.toInt(), true))
    private val boxColor by setting(ColorSetting("Box Color", 0xFF6B8AF6.toInt(), false))
    private val throughWalls by setting(BooleanValue("Through Walls", false))
    private val listSingle by setting(
        ListValue("List Single", arrayOf("Range", "Health", "Angle", "Distance"), ListSelectionMode.SINGLE, arrayOf("Range"))
    )
    private val listMulti by setting(
        ListValue(
            "List Multi",
            arrayOf("Players", "Mobs", "Invisible", "Teams", "NPC"),
            ListSelectionMode.MULTIPLE,
            arrayOf("Players", "Mobs")
        )
    )
}
