package org.oxygen.gui.clickgui.brisk.elements.mod.menu

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.brisk.ClickGuiTheme
import org.oxygen.gui.clickgui.brisk.ClickUI
import org.oxygen.gui.clickgui.brisk.elements.mod.UISettings
import org.oxygen.module.setting.Setting
import org.oxygen.utils.render.RenderUtil

class UICheck(parent: ClickUI, private val set: Setting<*>) : UISettings(parent, set) {
    private var x = 0
    private var y = 0

    override fun draw(x: Int, y: Float, mouseX: Int): Float {
        this.x = x
        this.y = y.toInt()

        val font = Oxygen.fontmanager.font(15)
        font.drawString(this.set.name, this.x.toFloat(), this.y.toFloat(), ClickGuiTheme.settingLabel)
        this.x += font.getStringWidth(this.set.name) + 10

        RenderUtil.drawOutRoundRectLine(
            this.x.toDouble(),
            (this.y + 6).toDouble(),
            (this.x + 8).toDouble(),
            (this.y + 6).toDouble(),
            4,
            2f,
            ClickGuiTheme.switchBorder
        )

        val enabled = this.set.getBooleanValue()!!.value
        RenderUtil.circle(
            (if (enabled) this.x + 8 else this.x).toFloat(),
            (this.y + 6).toFloat(),
            3f,
            if (enabled) ClickGuiTheme.indicatorOn else ClickGuiTheme.indicatorOff
        )
        return this.y.toFloat()
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int): Boolean {
        if (mouseButton == 0 && (mouseX >= x - 5 && mouseX <= x + 13 && mouseY >= (y + 2) && mouseY <= (y + 10))) {
            val value = this.set.getBooleanValue()!!
            value.value = !value.value
        }
        return false
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
    }
}
