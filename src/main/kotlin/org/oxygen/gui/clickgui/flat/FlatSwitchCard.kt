package org.oxygen.gui.clickgui.flat

import org.oxygen.module.setting.BooleanValue

internal class FlatSwitchCard(screen: FlatClickGui, private val set: BooleanValue) :
    FlatSettingCard(screen, set) {

    private var progress = if (set.value) 1f else 0f

    override fun height(): Float = 48f

    override fun draw(mx: Float, my: Float) {
        drawCard()
        val cy = y + 24f
        ui.drawText(16, ui.fitText(16, set.name, width - 32f - 38f - 12f), x + 16f, cy, pal.ink)

        progress = screen.approach(progress, if (set.value) 1f else 0f, 18f)
        ui.drawSwitchWidget(x + width - 16f - 38f, cy - 11f, 38f, 22f, progress, pal)
    }

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && isHovered(mx, my)) {
            set.value = !set.value
            return true
        }
        return false
    }
}
