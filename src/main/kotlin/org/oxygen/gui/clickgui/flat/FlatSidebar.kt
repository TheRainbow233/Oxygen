package org.oxygen.gui.clickgui.flat

import org.oxygen.module.Category
import org.oxygen.utils.Lang

internal class FlatSidebar(private val screen: FlatClickGui) {

    private val ui get() = screen.ui
    private val pal get() = screen.palette

    private val categories = Category.values().filter { it != Category.ClientSetting }
    private val hover = FloatArray(categories.size)
    private val hitRects = Array(categories.size) { FlatRect(0f, 0f, 0f, 0f) }
    private var clientSettingHover = 0f
    private val clientSettingRect = FlatRect(
        FlatMetrics.CS_BUTTON_X, FlatMetrics.CS_BUTTON_Y,
        FlatMetrics.CS_BUTTON_W, FlatMetrics.CS_BUTTON_H
    )

    fun reset() {
        for (i in hover.indices) hover[i] = 0f
        clientSettingHover = 0f
    }

    fun draw(mx: Float, my: Float) {
        val pal = pal
        val winX = FlatMetrics.WIN_X
        val winY = FlatMetrics.WIN_Y

        val markSize = 40f
        val brandGap = 12f
        val brandSize = 26
        val brandTracking = brandSize * 0.06f
        val suffix = "XYGEN"
        val suffixW = ui.textWidth(brandSize, suffix, brandTracking)
        val groupW = markSize + brandGap + suffixW
        val brandCy = winY + 46f
        val markX = FlatMetrics.CAT_X + (FlatMetrics.CAT_W - groupW) / 2f
        val markY = brandCy - markSize / 2f

        ui.drawSoftShadow(markX, markY, markSize, markSize, 13f, pal.accentShadowRgb, 0.22f, 5f, 3f, 4)
        ui.drawRoundedRect(markX, markY, markSize, markSize, 13f, pal.accent)
        ui.drawTextCentered(25, "O", markX + markSize / 2f, brandCy, FlatTheme.WHITE)

        ui.drawText(brandSize, suffix, markX + markSize + brandGap, brandCy, pal.ink, brandTracking)

        ui.drawText(11, "CATEGORIES", winX + 28f, winY + 108f, pal.muted, 11f * 0.22f)

        for (i in categories.indices) {
            val category = categories[i]
            val rx = FlatMetrics.CAT_X
            val ry = FlatMetrics.CAT_TOP + i.toFloat() * (FlatMetrics.CAT_H + FlatMetrics.CAT_GAP)
            val rect = FlatRect(rx, ry, FlatMetrics.CAT_W, FlatMetrics.CAT_H)
            hitRects[i] = rect

            val active = category == screen.currentCategory
            val hovered = !active && rect.contains(mx, my)
            hover[i] = screen.approach(hover[i], if (hovered) 1f else 0f, 16f)
            val e = hover[i]

            if (active) {
                ui.drawSoftShadow(rx, ry, rect.w, rect.h, 14f, pal.accentShadowRgb, 0.26f, 8f, 4f, 3)
                ui.drawRoundedRect(rx, ry, rect.w, rect.h, 14f, pal.accent)
            } else if (e > 0.01f) {
                ui.drawRoundedRect(
                    rx, ry, rect.w, rect.h, 14f,
                    withAlpha(pal.accentSoft, (alphaOf(pal.accentSoft) / 255f) * e)
                )
            }

            val cy = rect.cy
            val iconColor = if (active) FlatTheme.WHITE else lerpColor(pal.muted, pal.accentDeep, e)
            val nameColor = if (active) FlatTheme.WHITE else lerpColor(pal.ink2, pal.accentDeep, e)
            ui.drawIcon(26, FlatIcons.of(category), rx + 13f + 13f, cy, iconColor)
            ui.drawText(17, category.type, rx + 51f, cy, nameColor)

            val countText = screen.modulesOf(category).size.toString()
            val countW = ui.textWidth(12, countText) + 16f
            val chipRect = FlatRect(rx + rect.w - 13f - countW, cy - 9.5f, countW, 19f)
            if (active) {
                ui.drawRoundedRect(chipRect.x, chipRect.y, chipRect.w, chipRect.h, 9.5f, 0x33FFFFFF.toInt())
                ui.drawTextCentered(12, countText, chipRect.cx, cy, 0xDBFFFFFF.toInt())
            } else {
                ui.drawRoundedRect(chipRect.x, chipRect.y, chipRect.w, chipRect.h, 9.5f, pal.card)
                ui.drawRoundedOutline(chipRect.x, chipRect.y, chipRect.w, chipRect.h, 9.5f, pal.cardBorder, 1f)
                ui.drawTextCentered(12, countText, chipRect.cx, cy, pal.muted)
            }
        }

        val csActive = screen.clientSettingOpen
        val csHovered = clientSettingRect.contains(mx, my)
        clientSettingHover = screen.approach(clientSettingHover, if (!csActive && csHovered) 1f else 0f, 16f)
        val csE = clientSettingHover
        val bx = clientSettingRect.x
        val by = clientSettingRect.y
        val bw = clientSettingRect.w
        val bh = clientSettingRect.h
        if (csActive) {
            ui.drawSoftShadow(bx, by, bw, bh, 15f, pal.accentShadowRgb, 0.26f, 8f, 4f, 3)
            ui.drawRoundedRect(bx, by, bw, bh, 15f, pal.accent)
        } else {
            ui.drawSoftShadow(bx, by, bw, bh, 15f, pal.cardShadowRgb, 0.08f, 3f, 2f, 2)
            ui.drawRoundedRect(bx, by, bw, bh, 15f, lerpColor(pal.card, pal.accentSoft, csE * 0.8f))
            ui.drawRoundedOutline(bx, by, bw, bh, 15f, lerpColor(pal.cardBorder, pal.accent, csE * 0.7f), 1f)
        }
        val csIconColor = if (csActive) FlatTheme.WHITE else lerpColor(pal.muted, pal.accentDeep, csE)
        val csTextColor = if (csActive) FlatTheme.WHITE else lerpColor(pal.ink2, pal.accentDeep, csE)
        ui.drawIcon(24, FlatIcons.CLIENT, bx + 12f + 12f, by + bh / 2f, csIconColor)
        ui.drawText(16, Lang.tr("clickgui.clientsetting.button"), bx + 12f + 24f + 11f, by + bh / 2f, csTextColor)
        ui.drawText(18, "\u203a", bx + bw - 22f, by + bh / 2f, lerpColor(pal.muted2, FlatTheme.WHITE, if (csActive) 1f else csE))

        val footerDividerY = winY + FlatMetrics.WIN_H - 51f
        ui.drawRect(winX + 26f, footerDividerY, FlatMetrics.CAT_W - 16f, 1f, pal.divider)
        val footerCy = winY + FlatMetrics.WIN_H - 27.5f
        ui.drawCircle(winX + 29.5f, footerCy, 3.5f, pal.accent)
        ui.drawText(12, "Oxygen", winX + 40f, footerCy, pal.muted, 12f * 0.03f)
        ui.drawTextRight(11, "v20220629", winX + 26f + FlatMetrics.CAT_W - 16f, footerCy, pal.muted2, 11f * 0.10f)
    }

    fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return false
        for (i in categories.indices) {
            if (hitRects[i].contains(mx, my)) {
                screen.switchCategory(categories[i])
                return true
            }
        }
        if (clientSettingRect.contains(mx, my)) {
            screen.toggleClientSetting()
            return true
        }
        return false
    }
}
