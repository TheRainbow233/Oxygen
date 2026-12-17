package org.oxygen.module.modules.client

import org.oxygen.Oxygen
import org.oxygen.accounts.AccountExecutor
import org.oxygen.annotations.ModuleInfo
import org.oxygen.gui.hud.HudManager
import org.oxygen.gui.hud.NotificationHudElement
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ListSelectionMode
import org.oxygen.module.setting.ListValue

@ModuleInfo(name = "Client", category = Category.ClientSetting, noSetEnable = true)
class Client : Module() {

    val customFontSetting: ListValue = setting(
        ListValue(
            "CustomFont",
            arrayOf(DEFAULT_FONT_OPTION),
            ListSelectionMode.SINGLE,
            arrayOf(DEFAULT_FONT_OPTION),
            onChanged = { Oxygen.fontmanager.reload() }
        )
    )

    val targetEntitySetting: ListValue = setting(
        ListValue(
            "TargetEntity",
            arrayOf("Players", "Mobs", "Animals", "Invisibles", "Dead"),
            ListSelectionMode.MULTIPLE,
            arrayOf("Players")
        )
    )

    val notification by setting(BooleanValue("Notification", true))

    val customFontName: String
        get() = customFontSetting.selected() ?: DEFAULT_FONT_OPTION

    init {
        updateFontOptions(Oxygen.fontmanager.scanCustomFonts())
        refreshFontsAsync()
        HudManager.register(NotificationHudElement(this))
    }

    fun targetEnabled(option: String): Boolean = targetEntitySetting.isSelected(option)

    fun refreshFontsAsync() {
        AccountExecutor.execute {
            val names = Oxygen.fontmanager.scanCustomFonts()
            mc.addScheduledTask {
                updateFontOptions(names)
            }
        }
    }

    private fun updateFontOptions(names: List<String>) {
        val options = ArrayList<String>(names.size + 1)
        options.add(DEFAULT_FONT_OPTION)
        options.addAll(names)
        customFontSetting.setOptions(options)
    }

    companion object {
        const val DEFAULT_FONT_OPTION = "Default"
    }
}
