package org.oxygen.gui.clickgui.flat

import org.oxygen.module.setting.ColorSetting

internal class FlatColorCard(screen: FlatClickGui, private val set: ColorSetting) :
    FlatSettingCard(screen, set) {

    private var hover = 0f
    private var chipRect = FlatRect(0f, 0f, 0f, 0f)

    override fun height(): Float = 60f

    override fun draw(mx: Float, my: Float) {
        drawCard()
        val cy = y + 30f

        ui.drawText(16, ui.fitText(16, set.name, width - 32f - 140f), x + 16f, cy, pal.ink)

        val hex = hexColor(set.rgb)
        val hexW = ui.textWidth(13, hex, 13f * 0.03f)
        val chipW = 11f + hexW + 9f + 20f + 9f
        val chipH = 34f
        val chipX = x + width - 16f - chipW
        val chipY = cy - chipH / 2f
        chipRect = FlatRect(chipX, chipY, chipW, chipH)

        hover = screen.approach(hover, if (chipRect.contains(mx, my)) 1f else 0f, 16f)
        drawChip(chipX, chipY, chipW, chipH, 11f, hover)

        ui.drawText(13, hex, chipX + 11f, cy, pal.ink2, 13f * 0.03f)

        val sw = 20f
        val swX = chipX + chipW - 9f - sw
        val swY = cy - sw / 2f
        ui.drawRoundedRect(swX - 1f, swY + 1f, sw, sw, 7f, withAlpha(0x1E3264, 0.22f))
        ui.drawRoundedRect(swX, swY, sw, sw, 7f, (0xFF shl 24) or set.rgb)
        ui.drawRoundedOutline(swX, swY, sw, sw, 7f, 0xFFFFFFFF.toInt(), 2f)
    }

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && isHovered(mx, my)) {
            screen.openPopup(FlatColorPopup(screen, set))
            return true
        }
        return false
    }
}
