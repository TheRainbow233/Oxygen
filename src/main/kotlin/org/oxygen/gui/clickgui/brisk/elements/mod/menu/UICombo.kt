package org.oxygen.gui.clickgui.brisk.elements.mod.menu

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.brisk.ClickGuiTheme
import org.oxygen.gui.clickgui.brisk.ClickUI
import org.oxygen.gui.clickgui.brisk.elements.mod.UISettings
import org.oxygen.module.setting.Setting
import org.oxygen.utils.render.RenderUtil

class UICombo(parent: ClickUI, private val set: Setting<*>) : UISettings(parent, set) {
    private var width = 0
    private var x = 0
    private var y = 0f

    override fun draw(x: Int, y: Float, mouseX: Int): Float {
        this.x = x
        this.y = y
        this.width = 0

        val font = Oxygen.fontmanager.font(15)
        val modeValue = this.set.getModeValue()!!
        val options = modeValue.getOptions()

        font.drawString(this.set.name, this.x.toFloat(), this.y.toInt().toFloat(), ClickGuiTheme.settingLabel)

        var height = 12
        for (i in options.indices) {
            val modName = options[i]
            RenderUtil.drawRect(
                (this.x + this.width).toDouble(),
                (this.y + height + 4).toDouble(),
                (this.x + 4 + this.width).toDouble(),
                (this.y + height + 8).toDouble(),
                if (modeValue.value == modName) ClickGuiTheme.indicatorOn else ClickGuiTheme.indicatorOff
            )
            font.drawString(
                modName,
                (this.x + 7 + this.width).toFloat(),
                (this.y + height).toInt().toFloat(),
                ClickGuiTheme.settingLabel
            )

            if ((parent.x + parent.widthIn) > (this.x + this.width + (font.getStringWidth(modName) + 15) * 2.5)) {
                this.width += font.getStringWidth(modName) + 15
            } else if (i != options.size - 1) {
                this.width = 0
                height += 12
            }
        }

        return this.y + height
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int): Boolean {
        if (mouseButton != 0) {
            return false
        }
        val font = Oxygen.fontmanager.font(15)
        val modeValue = this.set.getModeValue()!!
        val options = modeValue.getOptions()
        var width = 0
        var height = 12
        for (s in options) {
            if (mouseX >= x + width && mouseX <= x + width + 4 && mouseY >= (this.y + height + 4) && mouseY <= (this.y + height + 8)) {
                modeValue.value = s
                return true
            }
            if ((parent.x + parent.widthIn) > (this.x + width + (font.getStringWidth(s) + 15) * 2.5)) {
                width += font.getStringWidth(s) + 15
            } else {
                width = 0
                height += 12
            }
        }
        return false
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
    }
}
