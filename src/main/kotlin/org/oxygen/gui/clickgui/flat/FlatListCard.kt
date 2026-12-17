package org.oxygen.gui.clickgui.flat

import org.oxygen.module.setting.ListSelectionMode
import org.oxygen.module.setting.ListValue
import org.oxygen.utils.Lang
import kotlin.math.max

internal class FlatListCard(screen: FlatClickGui, private val set: ListValue) :
    FlatSettingCard(screen, set) {

    private var opened = false
    private var hover = 0f

    private var chipX = 0f
    private var chipY = 0f
    private var chipW = 0f
    private val chipH = 32f

    private var overlayX = 0f
    private var overlayY = 0f
    private var overlayW = 0f
    private var overlayH = 0f
    private var overlayItemH = 34f
    private val overlayPad = 5f
    private val maxOverlayListH = 238f
    private var overlayScroll = 0f
    private var overlayMaxScroll = 0f
    private var overlayScrollbarHit = FlatRect(0f, 0f, 0f, 0f)

    override fun height(): Float = 58f

    override val hasOverlay: Boolean get() = opened

    override fun closeOverlay() {
        opened = false
        overlayScroll = 0f
    }

    override fun draw(mx: Float, my: Float) {
        drawCard()
        val cy = y + 29f

        ui.drawText(16, ui.fitText(16, set.name, width - 32f - 168f), x + 16f, cy, pal.ink)

        val summary = summaryText()
        val textW = ui.textWidth(14, summary)
        chipW = 12f + textW + 5f + 20f + 9f
        chipX = x + width - 16f - chipW
        chipY = cy - chipH / 2f
        val chipRect = FlatRect(chipX, chipY, chipW, chipH)

        val hovered = opened || chipRect.contains(mx, my)
        hover = screen.approach(hover, if (hovered) 1f else 0f, 16f)
        drawChip(chipX, chipY, chipW, chipH, 10f, hover)

        ui.drawText(14, summary, chipX + 12f, cy, pal.accentDeep)
        ui.drawIcon(20, FlatIcons.EXPAND, chipX + chipW - 9f - 10f, cy, pal.muted)
    }

    private fun summaryText(): String {
        val selected = set.value
        if (selected.isEmpty()) return Lang.tr("clickgui.list.empty")
        if (set.mode == ListSelectionMode.SINGLE) return selected.first()
        if (selected.size == 1) return selected.first()
        return Lang.tr("clickgui.list.selected_count", selected.size)
    }

    override fun drawOverlay(mx: Float, my: Float) {
        if (!opened) return
        val options = set.getOptions()
        if (options.isEmpty()) return

        var maxOptW = 0f
        for (option in options) {
            maxOptW = max(maxOptW, ui.textWidth(14, option))
        }
        overlayW = max(max(chipW, 190f), maxOptW + 66f)
        overlayX = chipX + chipW - overlayW
        val contentH = options.size * overlayItemH
        overlayMaxScroll = max(0f, contentH - maxOverlayListH)
        overlayScroll = overlayScroll.coerceIn(0f, overlayMaxScroll)
        overlayH = overlayPad * 2f + minOf(contentH, maxOverlayListH)
        overlayY = chipY + chipH + 6f
        val maxY = FlatMetrics.WIN_Y + FlatMetrics.WIN_H - 10f
        if (overlayY + overlayH > maxY) overlayY = maxY - overlayH
        if (overlayY < FlatMetrics.WIN_Y + 10f) overlayY = FlatMetrics.WIN_Y + 10f

        ui.drawSoftShadow(overlayX, overlayY, overlayW, overlayH, 12f, pal.cardShadowRgb, 0.24f, 8f, 4f, 3)
        ui.drawRoundedRect(overlayX, overlayY, overlayW, overlayH, 12f, pal.floatBg)
        ui.drawRoundedOutline(overlayX, overlayY, overlayW, overlayH, 12f, pal.cardBorder, 1f)

        val listX = overlayX + overlayPad
        val listY = overlayY + overlayPad
        val listW = overlayW - overlayPad * 2f
        val listH = overlayH - overlayPad * 2f

        ui.enableScissor(listX, listY, listW, listH)
        try {
            for (i in options.indices) {
                val iy = listY + i * overlayItemH - overlayScroll
                if (iy + overlayItemH < listY || iy > listY + listH) continue
                val option = options[i]
                val item = FlatRect(listX, iy, listW - if (overlayMaxScroll > 0.5f) 6f else 0f, overlayItemH)
                val selected = set.isSelected(option)
                val itemHovered = item.contains(mx, my) && my >= listY && my <= listY + listH
                if (itemHovered) {
                    ui.drawRoundedRect(item.x, item.y + 1f, item.w, item.h - 2f, 8f, pal.accentSofter)
                } else if (selected) {
                    ui.drawRoundedRect(item.x, item.y + 1f, item.w, item.h - 2f, 8f, withAlpha(pal.accentSoft, 0.7f))
                }
                drawIndicator(item.x + 16f, iy + overlayItemH / 2f, selected)
                ui.drawText(
                    14, option, item.x + 34f, iy + overlayItemH / 2f,
                    if (selected) pal.accentDeep else pal.ink
                )
            }
        } finally {
            ui.disableScissor()
        }

        if (overlayMaxScroll > 0.5f) {
            val barW = 4f
            val barX = overlayX + overlayW - 9f
            val trackY = listY + 2f
            val trackH = listH - 4f
            val thumbH = max(24f, trackH * listH / (listH + overlayMaxScroll))
            val thumbY = trackY + (overlayScroll / overlayMaxScroll) * (trackH - thumbH)
            overlayScrollbarHit = FlatRect(barX - 5f, trackY, 14f, trackH)
            ui.drawRoundedRect(barX, thumbY, barW, thumbH, 2f, scaleAlpha(pal.scroll, 0.8f))
        } else {
            overlayScrollbarHit = FlatRect(0f, 0f, 0f, 0f)
        }
    }

    private fun drawIndicator(cx: Float, cy: Float, selected: Boolean) {
        if (set.mode == ListSelectionMode.SINGLE) {
            if (selected) {
                ui.drawCircle(cx, cy, 8f, pal.accent)
                ui.drawCircle(cx, cy, 3.2f, pal.floatBg)
            } else {
                ui.drawCircleOutline(cx, cy, 8f, pal.cardBorder, 1.4f)
            }
            return
        }
        val size = 16f
        val boxX = cx - size / 2f
        val boxY = cy - size / 2f
        if (selected) {
            ui.drawRoundedRect(boxX, boxY, size, size, 5f, pal.accent)
            ui.drawIcon(13, FlatIcons.CHECK, cx, cy, pal.floatBg)
        } else {
            ui.drawRoundedRect(boxX, boxY, size, size, 5f, pal.surface2)
            ui.drawRoundedOutline(boxX, boxY, size, size, 5f, pal.cardBorder, 1.4f)
        }
    }

    override fun mouseClickedOverlay(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0 || !opened) return false
        if (mx >= overlayX && mx <= overlayX + overlayW && my >= overlayY && my <= overlayY + overlayH) {
            val listY = overlayY + overlayPad
            val listH = overlayH - overlayPad * 2f
            if (my >= listY && my <= listY + listH) {
                val options = set.getOptions()
                val index = ((my - listY + overlayScroll) / overlayItemH).toInt()
                if (index in options.indices) {
                    set.select(options[index])
                    if (set.mode == ListSelectionMode.SINGLE) {
                        opened = false
                    }
                    return true
                }
            }
            return true
        }
        opened = false
        return false
    }

    override fun mouseScrolledOverlay(mx: Float, my: Float, amount: Float): Boolean {
        if (!opened) return false
        if (mx >= overlayX && mx <= overlayX + overlayW && my >= overlayY && my <= overlayY + overlayH) {
            overlayScroll = (overlayScroll - amount * 32f).coerceIn(0f, overlayMaxScroll)
            return true
        }
        return false
    }

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && isHovered(mx, my)) {
            opened = !opened
            return true
        }
        return false
    }
}
