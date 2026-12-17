package org.oxygen.gui.clickgui.flat

import org.oxygen.module.setting.ModeValue
import kotlin.math.max

internal class FlatModeCard(screen: FlatClickGui, private val set: ModeValue) :
    FlatSettingCard(screen, set) {

    private var opened = false
    private var hover = 0f
    private var cachedOptions: List<String>? = null

    private var chipX = 0f
    private var chipY = 0f
    private var chipW = 0f
    private val chipH = 32f

    private var overlayX = 0f
    private var overlayY = 0f
    private var overlayW = 0f
    private var overlayItemH = 32f
    private var overlayPad = 4f

    override fun height(): Float = 58f

    override val hasOverlay: Boolean get() = opened

    override fun closeOverlay() {
        opened = false
    }

    override fun draw(mx: Float, my: Float) {
        drawCard()
        val cy = y + 29f

        ui.drawText(16, ui.fitText(16, set.name, width - 32f - 150f), x + 16f, cy, pal.ink)

        val value = set.value
        val textW = ui.textWidth(14, value)
        chipW = 12f + textW + 5f + 20f + 9f
        chipX = x + width - 16f - chipW
        chipY = cy - chipH / 2f
        val chipRect = FlatRect(chipX, chipY, chipW, chipH)

        val hovered = opened || chipRect.contains(mx, my)
        hover = screen.approach(hover, if (hovered) 1f else 0f, 16f)
        drawChip(chipX, chipY, chipW, chipH, 10f, hover)

        ui.drawText(14, value, chipX + 12f, cy, pal.accentDeep)
        ui.drawIcon(20, FlatIcons.EXPAND, chipX + chipW - 9f - 10f, cy, pal.muted)
    }

    override fun drawOverlay(mx: Float, my: Float) {
        if (!opened) return
        val options = options()
        if (options.isEmpty()) return

        var maxOptW = 0f
        for (option in options) {
            maxOptW = max(maxOptW, ui.textWidth(14, option))
        }
        overlayW = max(chipW, maxOptW + 28f)
        overlayX = chipX + chipW - overlayW
        overlayPad = 4f
        overlayItemH = 32f
        val overlayH = overlayPad * 2f + options.size * overlayItemH
        overlayY = chipY + chipH + 6f
        val maxY = FlatMetrics.WIN_Y + FlatMetrics.WIN_H - 10f
        if (overlayY + overlayH > maxY) overlayY = maxY - overlayH

        ui.drawSoftShadow(overlayX, overlayY, overlayW, overlayH, 12f, pal.cardShadowRgb, 0.24f, 8f, 4f, 3)
        ui.drawRoundedRect(overlayX, overlayY, overlayW, overlayH, 12f, pal.floatBg)
        ui.drawRoundedOutline(overlayX, overlayY, overlayW, overlayH, 12f, pal.cardBorder, 1f)

        for (i in options.indices) {
            val iy = overlayY + overlayPad + i * overlayItemH
            val item = FlatRect(overlayX + 4f, iy, overlayW - 8f, overlayItemH)
            if (item.contains(mx, my)) {
                ui.drawRoundedRect(item.x, item.y, item.w, item.h, 8f, pal.accentSofter)
            }
            val selected = options[i].equals(set.value, ignoreCase = true)
            ui.drawText(14, options[i], item.x + 12f, iy + overlayItemH / 2f, if (selected) pal.accentDeep else pal.ink)
        }
    }

    override fun mouseClickedOverlay(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !opened) return false
        val options = options()
        val overlayH = overlayPad * 2f + options.size * overlayItemH
        if (mx >= overlayX && mx <= overlayX + overlayW && my >= overlayY && my <= overlayY + overlayH) {
            for (i in options.indices) {
                val iy = overlayY + overlayPad + i * overlayItemH
                if (my >= iy && my <= iy + overlayItemH) {
                    set.value = options[i]
                    opened = false
                    return true
                }
            }
            return true
        }
        opened = false
        return false
    }

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && isHovered(mx, my)) {
            opened = !opened
            return true
        }
        return false
    }

    private fun options(): List<String> {
        cachedOptions?.let { return it }
        val list = set.getOptions()
        cachedOptions = list
        return list
    }
}
