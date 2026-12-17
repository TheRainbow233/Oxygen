package org.oxygen.gui.clickgui.brisk

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.brisk.elements.UICategory
import org.oxygen.gui.clickgui.brisk.elements.mod.UIMods
import org.oxygen.gui.clickgui.brisk.elements.mod.UISettings
import org.oxygen.gui.clickgui.brisk.elements.mod.menu.UICheck
import org.oxygen.gui.clickgui.brisk.elements.mod.menu.UICombo
import org.oxygen.gui.clickgui.brisk.elements.mod.menu.UISlider
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.TextSetting
import org.oxygen.module.setting.ColorSetting
import org.oxygen.module.setting.ItemSetting
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue

class UIManager(val clickUI: ClickUI) {
    val category = ArrayList<UICategory>()
    val mods = ArrayList<UIMods>()
    val settings = HashMap<Module, ArrayList<UISettings>>()

    init {
        UIMods.extended = null
        UICategory.currentCategory = Category.Combat
        for (cat in Category.values()) {
            if (cat == Category.ClientSetting) continue
            this.category.add(UICategory(this.clickUI, cat))
        }

        for (mod in Oxygen.moduleManager.modules) {
            this.mods.add(UIMods(this.clickUI, mod))
            this.initSettings(mod)
        }
    }

    fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        this.drawCategory()
        this.drawModList()
        this.drawSettings(mouseX)
    }

    fun drawCategory() {
        val x = this.clickUI.x + 10
        var y = this.clickUI.y + 35
        for (cat in this.category) {
            cat.x = x
            cat.y = y.toDouble()
            cat.draw()
            y += 30
        }
    }

    fun drawModList() {
        val x = this.clickUI.x + 110
        var y: Float = this.clickUI.y + UIMods.startY + 8
        for (mod in this.mods) {
            if (mod.mod.category == UICategory.currentCategory) {
                mod.x = x
                mod.y = y
                mod.draw()
                y += 20f
            }
        }
        UIMods.allHeight = y - UIMods.startY
    }

    fun drawSettings(mouseX: Int) {
        val extended = UIMods.extended
        if (extended == null) {
            Oxygen.fontmanager.font(20).drawString(
                "Module" + " No Settings.",
                (this.clickUI.x + 210).toFloat(),
                (this.clickUI.y + 5).toFloat(),
                ClickGuiTheme.panelHint
            )
            return
        }

        val x = this.clickUI.x + 210
        var y: Float = this.clickUI.y + UISettings.startY + 5
        Oxygen.fontmanager.font(20).drawString(
            extended.name,
            x.toFloat(),
            (y.toInt() + 1).toFloat(),
            ClickGuiTheme.panelTitle
        )
        y += 20f

        val list = this.settings[extended] ?: emptyList()
        for (s in list) {
            if (s.type is ModeValue && s.isVisible()) {
                y = s.draw(x, y, mouseX) + 15
            }
        }
        for (s in list) {
            if (s.type is NumberValue && s.isVisible()) {
                y = s.draw(x, y, mouseX) + 10
            }
        }
        for (s in list) {
            if (s.type is BooleanValue && s.isVisible()) {
                y = s.draw(x, y, mouseX) + 15
            }
        }
        UISettings.allHeight = y - UISettings.startY
    }

    fun initSettings(mod: Module) {
        if (mod.settings.isNotEmpty()) {
            val s = ArrayList<UISettings>()
            val ordered = mod.settings.sortedBy { set ->
                when (set) {
                    is NumberValue -> 0
                    is TextSetting -> 1
                    is ModeValue -> 2
                    is ItemSetting -> 3
                    is ColorSetting -> 4
                    is BooleanValue -> 5
                    else -> 6
                }
            }
            for (set in ordered) {
                when (set) {
                    is ModeValue -> s.add(UICombo(this.clickUI, set))
                    is NumberValue -> s.add(UISlider(this.clickUI, set))
                    is BooleanValue -> s.add(UICheck(this.clickUI, set))
                }
            }
            this.settings[mod] = s
        }
    }

    fun handleMouseInput() {
        for (mod in this.mods) {
            mod.handleMouseInput()
        }

        UISettings.handleMouseInput(this.clickUI.x, this.clickUI.y, this.clickUI.heightIn)
    }

    fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        for (cat in this.category) {
            cat.mouseClicked(mouseX, mouseY, mouseButton)
        }

        for (mod in this.mods) {
            if (mod.mod.category == UICategory.currentCategory) {
                mod.mouseClicked(mouseX, mouseY, mouseButton)
            }
        }

        val extended = UIMods.extended ?: return
        for (s in this.settings[extended] ?: return) {
            if (!s.isVisible()) continue
            if (s.mouseClicked(mouseX, mouseY, mouseButton)) {
                return
            }
        }
    }

    fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        val extended = UIMods.extended ?: return
        for (s in this.settings[extended] ?: return) {
            if (!s.isVisible()) continue
            s.mouseReleased(mouseX, mouseY, state)
        }
    }

    fun keyTyped(typedChar: Char, keyCode: Int) {
    }
}
