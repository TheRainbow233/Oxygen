package org.oxygen.gui.clickgui.flat

import org.oxygen.module.Module
import org.oxygen.module.modules.client.Client
import org.oxygen.module.setting.ItemSetting
import org.oxygen.module.setting.ListValue
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ColorSetting
import org.oxygen.utils.Lang
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.module.setting.TextSetting
import kotlin.math.max

internal class FlatSettingsPanel(private val screen: FlatClickGui) {

    private val ui get() = screen.ui
    private val pal get() = screen.palette

    private var areaX = FlatMetrics.SETTINGS_X
    private var areaW = 728f
    private var contentX = FlatMetrics.SET_CONTENT_X
    private var contentW = FlatMetrics.SET_CONTENT_W
    private var contentRight = FlatMetrics.SET_CONTENT_RIGHT
    private var headerCy = FlatMetrics.SET_HEADER_CY
    private var descriptionY = FlatMetrics.WIN_Y + 78f
    private var dividerY = FlatMetrics.SET_DIVIDER_Y
    private var listTop = FlatMetrics.SET_LIST_TOP
    private var listBottom = FlatMetrics.SET_LIST_BOTTOM

    fun setClientSettingLayout(enabled: Boolean) {
        if (enabled) {
            areaX = FlatMetrics.CS_DETAIL_X - 8f
            areaW = FlatMetrics.CS_DETAIL_W + 16f
            contentX = FlatMetrics.CS_DETAIL_X
            contentW = FlatMetrics.CS_DETAIL_W
            contentRight = contentX + contentW
            headerCy = FlatMetrics.CS_BODY_TOP + 26f
            descriptionY = FlatMetrics.CS_BODY_TOP + 60f
            dividerY = FlatMetrics.CS_BODY_TOP + 82f
            listTop = FlatMetrics.CS_BODY_TOP + 100f
            listBottom = FlatMetrics.CS_BODY_BOTTOM
        } else {
            areaX = FlatMetrics.SETTINGS_X
            areaW = 728f
            contentX = FlatMetrics.SET_CONTENT_X
            contentW = FlatMetrics.SET_CONTENT_W
            contentRight = FlatMetrics.SET_CONTENT_RIGHT
            headerCy = FlatMetrics.SET_HEADER_CY
            descriptionY = FlatMetrics.WIN_Y + 78f
            dividerY = FlatMetrics.SET_DIVIDER_Y
            listTop = FlatMetrics.SET_LIST_TOP
            listBottom = FlatMetrics.SET_LIST_BOTTOM
        }
    }

    fun closeOverlayCard() {
        overlayCard?.closeOverlay()
        overlayCard = null
    }

    fun hasOpenOverlay(): Boolean = overlayCard?.hasOverlay == true

    private val cardsByModule = HashMap<Module, List<FlatSettingCard>>()
    private val drawnCards = ArrayList<FlatSettingCard>()

    private var scroll = 0f
    private var scrollTarget = 0f
    private var contentHeight = 0f
    private var viewportHeight = 0f

    private var overlayCard: FlatSettingCard? = null

    private var toggleHover = 0f
    private var switchAnim = 0f
    private var toggleRect = FlatRect(0f, 0f, 0f, 0f)

    private var barDrag = false
    private var barGrabOffset = 0f
    private var barHit = FlatRect(0f, 0f, 0f, 0f)
    private var thumbHit = FlatRect(0f, 0f, 0f, 0f)
    private var maxScrollNow = 0f

    fun reset() {
        onModuleChanged()
    }

    fun onModuleChanged() {
        overlayCard?.closeOverlay()
        overlayCard = null
        scroll = 0f
        scrollTarget = 0f
        contentHeight = 0f
        toggleHover = 0f
        barDrag = false
        drawnCards.clear()
        val mod = screen.selectedModule
        if (mod is Client) {
            mod.refreshFontsAsync()
        }
        val on = mod?.toggle ?: false
        switchAnim = if (on) 1f else 0f
    }

    private fun settingRank(setting: Setting<*>): Int = when (setting) {
        is NumberValue -> 0
        is TextSetting -> 1
        is ModeValue -> 2
        is ListValue -> 2
        is ItemSetting -> 3
        is ColorSetting -> 4
        is BooleanValue -> 5
        else -> 6
    }

    private fun cardsFor(module: Module): List<FlatSettingCard> {
        cardsByModule[module]?.let { return it }
        val list = ArrayList<FlatSettingCard>()
        for (setting in module.settings.sortedBy { settingRank(it) }) {
            val card = createCard(setting) ?: continue
            list.add(card)
        }
        cardsByModule[module] = list
        return list
    }

    private fun createCard(setting: Setting<*>): FlatSettingCard? = when (setting) {
        is NumberValue -> FlatSliderCard(screen, setting)
        is BooleanValue -> FlatSwitchCard(screen, setting)
        is ModeValue -> FlatModeCard(screen, setting)
        is ListValue -> FlatListCard(screen, setting)
        is TextSetting -> FlatTextCard(screen, setting)
        is ColorSetting -> FlatColorCard(screen, setting)
        is ItemSetting -> FlatItemCard(screen, setting)
        else -> null
    }

    fun draw(mx: Float, my: Float) {
        val pal = pal
        val mod = screen.selectedModule
        if (mod == null) {
            ui.drawTextCentered(
                16, Lang.tr("clickgui.settings.select_module"),
                contentX + contentW / 2f,
                FlatMetrics.WIN_Y + FlatMetrics.WIN_H / 2f, pal.muted
            )
            return
        }

        drawHeader(mod, mx, my)

        val listTop = this.listTop
        val listBottom = this.listBottom
        val viewportH = listBottom - listTop
        viewportHeight = viewportH

        val cards = cardsFor(mod)
        var total = 0f
        var count = 0
        for (card in cards) {
            if (!card.visible) continue
            if (count > 0) total += FlatMetrics.CARD_GAP
            total += card.height()
            count++
        }
        contentHeight = total

        val maxScroll = max(0f, contentHeight - viewportH)
        maxScrollNow = maxScroll
        scrollTarget = scrollTarget.coerceIn(0f, maxScroll)
        val thumbH = if (maxScroll > 0.5f) max(40f, viewportH * viewportH / contentHeight) else 0f
        val usable = max(1f, viewportH - thumbH)
        if (barDrag && maxScroll > 0.5f) {
            val ratio = ((my - barGrabOffset - listTop) / usable).coerceIn(0f, 1f)
            scrollTarget = ratio * maxScroll
            scroll = scrollTarget
        } else {
            scroll += (scrollTarget - scroll) * (screen.dt * 20f).coerceIn(0f, 1f)
            scroll = scroll.coerceIn(0f, maxScroll)
        }

        drawnCards.clear()
        var py = listTop - scroll
        val hoverAllowed = my >= listTop && my <= listBottom
        val hoverY = if (hoverAllowed) my else -99999f

        ui.enableScissor(areaX, listTop, areaW, viewportH)
        try {
            if (count == 0) {
                ui.drawTextCentered(
                    14, Lang.tr("clickgui.settings.no_settings"),
                    contentX + contentW / 2f,
                    listTop + 70f, pal.muted
                )
            }
            for (card in cards) {
                if (!card.visible) continue
                val h = card.height()
                card.setBounds(contentX, py, contentW)
                if (py + h >= listTop && py <= listBottom) {
                    card.updateDrag(mx, my)
                    drawnCards.add(card)
                    card.draw(mx, hoverY)
                }
                py += h + FlatMetrics.CARD_GAP
            }
        } finally {
            ui.disableScissor()
        }

        if (maxScroll > 0.5f) {
            val barX = areaX + areaW - 12f - 4f
            val thumbY = listTop + (scroll / maxScroll) * usable
            barHit = FlatRect(barX - 6f, listTop, 18f, viewportH)
            thumbHit = FlatRect(barX - 6f, thumbY, 18f, thumbH)
            val active = barDrag || barHit.contains(mx, my)
            ui.drawRoundedRect(barX, thumbY, 4f, thumbH, 2f, scaleAlpha(pal.scroll, if (active) 1f else 0.75f))
        } else {
            barHit = FlatRect(0f, 0f, 0f, 0f)
            thumbHit = FlatRect(0f, 0f, 0f, 0f)
        }

        val ov = overlayCard
        if (ov != null && ov.hasOverlay) {
            ov.drawOverlay(mx, my)
        }
    }

    private fun drawHeader(mod: Module, mx: Float, my: Float) {
        val pal = pal
        val contentX = this.contentX
        val right = this.contentRight
        val titleCy = this.headerCy

        val titleTracking = 34f * 0.012f
        ui.drawText(34, mod.name, contentX, titleCy, pal.ink, titleTracking)
        val titleW = ui.textWidth(34, mod.name, titleTracking)

        val chipText = mod.category.type
        val chipW = ui.textWidth(13, chipText, 13f * 0.03f) + 22f
        val chipH = 25f
        val chipX = contentX + titleW + 13f
        ui.drawRoundedRect(chipX, titleCy - chipH / 2f, chipW, chipH, 12.5f, pal.accentSoft)
        ui.drawTextCentered(13, chipText, chipX + chipW / 2f, titleCy, pal.accentDeep, 13f * 0.03f)

        ui.drawText(13, FlatModuleInfo.describe(mod), contentX, descriptionY, pal.muted, 13f * 0.02f)

        val swW = 38f
        val swH = 22f
        val swX = right - swW
        val swY = titleCy - swH / 2f
        val enabledTextW = ui.textWidth(14, "Enabled")
        toggleRect = FlatRect(swX - 10f - enabledTextW - 8f, swY - 8f, swW + 10f + enabledTextW + 14f, swH + 16f)

        val disabled = mod.noSetToggle
        val hovered = !disabled && toggleRect.contains(mx, my)
        toggleHover = screen.approach(toggleHover, if (hovered) 1f else 0f, 16f)
        val target = if (mod.toggle) 1f else 0f
        switchAnim = screen.approach(switchAnim, target, 18f)

        ui.drawSwitchWidget(swX, swY, swW, swH, switchAnim, pal, if (disabled) 0.45f else 1f)
        val enabledColor = if (disabled) pal.muted2 else pal.accentDeep
        ui.drawTextRight(14, "Enabled", swX - 10f, titleCy, enabledColor)

        ui.drawRect(contentX, dividerY, contentW, 1f, pal.divider)
    }

    fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        val mod = screen.selectedModule ?: return false

        val ov = overlayCard
        if (ov != null && ov.hasOverlay) {
            val consumed = ov.mouseClickedOverlay(mx, my, button)
            if (!ov.hasOverlay) overlayCard = null
            if (consumed) return true
            ov.closeOverlay()
            overlayCard = null
            return true
        }

        if (button == 0 && !mod.noSetToggle && toggleRect.contains(mx, my)) {
            screen.toggleModule(mod)
            return true
        }

        if (maxScrollNow > 0.5f && barHit.contains(mx, my)) {
            if (thumbHit.contains(mx, my)) {
                barGrabOffset = my - thumbHit.y
            } else {
                barGrabOffset = thumbHit.h / 2f
                val usable = max(1f, viewportHeight - thumbHit.h)
                val ratio = ((my - barGrabOffset - listTop) / usable).coerceIn(0f, 1f)
                scrollTarget = ratio * maxScrollNow
                scroll = scrollTarget
            }
            barDrag = true
            return true
        }

        if (my >= listTop && my <= listBottom &&
            mx >= areaX && mx <= areaX + areaW
        ) {
            for (card in drawnCards) {
                if (card.isHovered(mx, my)) {
                    card.mouseClicked(mx, my, button)
                    if (card.hasOverlay) {
                        overlayCard = card
                    }
                    return true
                }
            }
            return true
        }
        return false
    }

    fun mouseReleased(button: Int) {
        barDrag = false
        for (list in cardsByModule.values) {
            for (card in list) card.mouseReleased(button)
        }
    }

    fun mouseScrolled(mx: Float, my: Float, amount: Float): Boolean {
        if (mx < areaX || mx > areaX + areaW) return false
        if (my < listTop || my > listBottom) return false
        val ov = overlayCard
        if (ov != null && ov.hasOverlay) {
            ov.mouseScrolledOverlay(mx, my, amount)
            return true
        }
        val maxScroll = max(0f, contentHeight - viewportHeight)
        scrollTarget = (scrollTarget - amount * 54f).coerceIn(0f, maxScroll)
        return true
    }
}
