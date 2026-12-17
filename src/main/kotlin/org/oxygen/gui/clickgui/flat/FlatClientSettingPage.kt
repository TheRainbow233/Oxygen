package org.oxygen.gui.clickgui.flat

import org.oxygen.managers.ConfigManager
import org.oxygen.managers.FileManager
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.utils.Lang
import java.awt.Desktop
import java.net.URI
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

internal enum class ClientSettingTab(val titleKey: String) {
    CLIENT("clickgui.clientsetting.tab.client"),
    CONFIG("clickgui.clientsetting.tab.config"),
    ABOUT("clickgui.clientsetting.tab.about")
}

internal class FlatClientSettingPage(private val screen: FlatClickGui) {

    private val ui get() = screen.ui
    private val pal get() = screen.palette

    private val tabs = ClientSettingTab.values().toList()
    private val tabHover = FloatArray(tabs.size)
    private val tabRects = Array(tabs.size) { FlatRect(0f, 0f, 0f, 0f) }

    var currentTab: ClientSettingTab = ClientSettingTab.CLIENT
        private set

    private data class RowHit(val module: Module, val rect: FlatRect)

    private val visibleRows = ArrayList<RowHit>()
    private val rowHover = HashMap<String, Float>()
    private val switchAnim = HashMap<String, Float>()
    private var scroll = 0f
    private var scrollTarget = 0f
    private var contentHeight = 0f
    private var viewportHeight = 0f
    private var maxScrollNow = 0f
    private var barDrag = false
    private var barGrabOffset = 0f
    private var barHit = FlatRect(0f, 0f, 0f, 0f)
    private var thumbHit = FlatRect(0f, 0f, 0f, 0f)

    private var profiles = ArrayList<String>()
    private var selectedProfile = ConfigManager.DEFAULT_PROFILE
    private var cfgScroll = 0f
    private var cfgScrollTarget = 0f
    private var cfgMaxScroll = 0f
    private var creatingProfile = false
    private var newName = ""
    private val newNameBuffer = FlatTextBuffer(24, { newName }, { newName = it })
    private var statusText: String? = null
    private var statusError = false
    private var statusUntil = 0L

    private var cfgNewRect = FlatRect(0f, 0f, 0f, 0f)
    private var cfgFolderRect = FlatRect(0f, 0f, 0f, 0f)
    private var cfgRefreshRect = FlatRect(0f, 0f, 0f, 0f)
    private val cfgActionRects = LinkedHashMap<String, FlatRect>()
    private val aboutLinkRects = LinkedHashMap<String, FlatRect>()
    private val aboutLinkHover = HashMap<String, Float>()

    fun reset() {
        currentTab = ClientSettingTab.CLIENT
        clearClientState()
        creatingProfile = false
        newName = ""
        statusText = null
        refreshProfiles()
    }

    fun onOpen() {
        clearClientState()
        refreshProfiles()
        if (currentTab == ClientSettingTab.CONFIG) {
            if (!profiles.contains(selectedProfile)) {
                selectedProfile = ConfigManager.activeProfile
            }
        }
    }

    private fun clearClientState() {
        scroll = 0f
        scrollTarget = 0f
        barDrag = false
        visibleRows.clear()
        rowHover.clear()
        switchAnim.clear()
    }

    private fun refreshProfiles() {
        profiles = ArrayList(ConfigManager.profiles())
        if (!profiles.contains(selectedProfile)) {
            selectedProfile = if (profiles.contains(ConfigManager.activeProfile)) {
                ConfigManager.activeProfile
            } else {
                ConfigManager.DEFAULT_PROFILE
            }
        }
    }

    fun setTab(tab: ClientSettingTab) {
        if (currentTab == tab) return
        currentTab = tab
        creatingProfile = false
        if (tab == ClientSettingTab.CONFIG) {
            refreshProfiles()
        }
        screen.onClientTabChanged()
    }

    fun draw(mx: Float, my: Float) {
        drawTop(mx, my)
        when (currentTab) {
            ClientSettingTab.CLIENT -> drawClientTab(mx, my)
            ClientSettingTab.CONFIG -> drawConfigTab(mx, my)
            ClientSettingTab.ABOUT -> drawAboutTab(mx, my)
        }
    }

    private fun drawTop(mx: Float, my: Float) {
        val title = Lang.tr("clickgui.clientsetting.title")
        ui.drawText(30, title, FlatMetrics.CS_X + FlatMetrics.CS_PAD_L, FlatMetrics.CS_TITLE_Y, pal.ink, 30f * 0.012f)
        ui.drawText(
            11, Lang.tr("clickgui.clientsetting.subtitle"),
            FlatMetrics.CS_X + FlatMetrics.CS_PAD_L, FlatMetrics.CS_SUB_Y, pal.muted, 11f * 0.20f
        )

        var totalW = 0f
        val widths = FloatArray(tabs.size)
        for (i in tabs.indices) {
            val w = max(92f, ui.textWidth(14, Lang.tr(tabs[i].titleKey)) + 32f)
            widths[i] = w
            totalW += w
        }
        totalW += (tabs.size - 1) * 3f + 8f
        val trackX = FlatMetrics.CS_X + FlatMetrics.CS_W - FlatMetrics.CS_PAD_R - totalW
        val trackY = FlatMetrics.WIN_Y + 24f
        val trackH = 40f
        ui.drawRoundedRect(trackX, trackY, totalW, trackH, 13f, pal.surface2)
        ui.drawRoundedOutline(trackX, trackY, totalW, trackH, 13f, pal.cardBorder, 1f)

        var tx = trackX + 4f
        for (i in tabs.indices) {
            val tab = tabs[i]
            val rect = FlatRect(tx, trackY + 4f, widths[i], 32f)
            tabRects[i] = rect
            val active = tab == currentTab
            val hovered = !active && rect.contains(mx, my)
            tabHover[i] = screen.approach(tabHover[i], if (hovered) 1f else 0f, 16f)
            val e = tabHover[i]
            if (active) {
                ui.drawSoftShadow(rect.x, rect.y, rect.w, rect.h, 10f, pal.accentShadowRgb, 0.22f, 4f, 3f, 4)
                ui.drawRoundedRect(rect.x, rect.y, rect.w, rect.h, 10f, pal.accent)
                ui.drawTextCentered(14, Lang.tr(tab.titleKey), rect.cx, rect.cy, FlatTheme.WHITE)
            } else {
                if (e > 0.01f) {
                    ui.drawRoundedRect(
                        rect.x, rect.y, rect.w, rect.h, 10f,
                        withAlpha(pal.accentSoft, (alphaOf(pal.accentSoft) / 255f) * e)
                    )
                }
                ui.drawTextCentered(
                    14, Lang.tr(tab.titleKey), rect.cx, rect.cy,
                    lerpColor(pal.muted, pal.accentDeep, e)
                )
            }
            tx += widths[i] + 3f
        }

        ui.drawRect(
            FlatMetrics.CS_X + FlatMetrics.CS_PAD_L, FlatMetrics.CS_DIVIDER_Y,
            FlatMetrics.CS_W - FlatMetrics.CS_PAD_L - FlatMetrics.CS_PAD_R, 1f, pal.divider
        )
    }

    private fun clientModules(): List<Module> {
        val order = listOf("Client", "ClickGui", "Rotations", "NoCommand", "Demo")
        return screen.modulesOf(Category.ClientSetting).sortedBy { module ->
            val index = order.indexOf(module.name)
            if (index < 0) 99 else index
        }
    }

    private fun drawClientTab(mx: Float, my: Float) {
        val modules = clientModules()
        val listX = FlatMetrics.CS_LIST_X
        val listW = FlatMetrics.CS_LIST_W
        val listTop = FlatMetrics.CS_BODY_TOP + 34f
        val listBottom = FlatMetrics.CS_BODY_BOTTOM
        val viewH = listBottom - listTop
        val rowH = 42f
        val gap = 5f
        viewportHeight = viewH
        contentHeight = if (modules.isEmpty()) 0f else modules.size * rowH + (modules.size - 1) * gap
        val maxScroll = max(0f, contentHeight - viewH)
        maxScrollNow = maxScroll
        scrollTarget = scrollTarget.coerceIn(0f, maxScroll)
        val thumbH = if (maxScroll > 0.5f) max(40f, viewH * viewH / contentHeight) else 0f
        val usable = max(1f, viewH - thumbH)
        if (barDrag && maxScroll > 0.5f) {
            val ratio = ((my - barGrabOffset - listTop) / usable).coerceIn(0f, 1f)
            scrollTarget = ratio * maxScroll
            scroll = scrollTarget
        } else {
            scroll += (scrollTarget - scroll) * (screen.dt * 20f).coerceIn(0f, 1f)
            scroll = scroll.coerceIn(0f, maxScroll)
        }

        ui.drawText(
            11, Lang.tr("clickgui.clientsetting.modules"),
            listX + 2f, FlatMetrics.CS_BODY_TOP + 10f, pal.muted, 11f * 0.20f
        )
        val countText = modules.size.toString()
        val countW = ui.textWidth(11, countText) + 16f
        val countRect = FlatRect(listX + listW - countW, FlatMetrics.CS_BODY_TOP + 0.5f, countW, 19f)
        ui.drawRoundedRect(countRect.x, countRect.y, countRect.w, countRect.h, 9.5f, pal.card)
        ui.drawRoundedOutline(countRect.x, countRect.y, countRect.w, countRect.h, 9.5f, pal.cardBorder, 1f)
        ui.drawTextCentered(11, countText, countRect.cx, countRect.cy, pal.muted)

        visibleRows.clear()
        val hoverAllowed = mx >= listX && mx <= listX + listW && my >= listTop && my <= listBottom
        ui.enableScissor(listX - 4f, listTop - 2f, listW + 8f, viewH + 4f)
        try {
            if (modules.isEmpty()) {
                ui.drawTextCentered(14, Lang.tr("clickgui.clientsetting.modules_empty"), listX + listW / 2f, listTop + 44f, pal.muted)
            }
            for (index in modules.indices) {
                val module = modules[index]
                val ry = listTop + index * (rowH + gap) - scroll
                if (ry + rowH < listTop || ry > listBottom) continue
                val rect = FlatRect(listX, ry, listW, rowH)
                visibleRows.add(RowHit(module, rect))
                drawClientRow(module, rect, mx, my, hoverAllowed)
            }
        } finally {
            ui.disableScissor()
        }

        if (maxScroll > 0.5f) {
            val barX = listX + listW + 2f
            val thumbY = listTop + (scroll / maxScroll) * usable
            barHit = FlatRect(barX - 5f, listTop, 14f, viewH)
            thumbHit = FlatRect(barX - 5f, thumbY, 14f, thumbH)
            val active = barDrag || barHit.contains(mx, my)
            ui.drawRoundedRect(barX, thumbY, 4f, thumbH, 2f, scaleAlpha(pal.scroll, if (active) 1f else 0.75f))
        } else {
            barHit = FlatRect(0f, 0f, 0f, 0f)
            thumbHit = FlatRect(0f, 0f, 0f, 0f)
        }

        ui.drawRect(
            FlatMetrics.CS_LIST_DIVIDER_X, FlatMetrics.CS_BODY_TOP + 4f,
            1f, FlatMetrics.CS_BODY_BOTTOM - FlatMetrics.CS_BODY_TOP - 4f, pal.divider
        )

        screen.settingsPanel.draw(mx, my)
    }

    private fun drawClientRow(module: Module, rect: FlatRect, mx: Float, my: Float, hoverAllowed: Boolean) {
        val selected = screen.selectedModule === module
        val hovered = hoverAllowed && rect.contains(mx, my)
        val hover = rowHover.getOrPut(module.name) { 0f }
        val nextHover = screen.approach(hover, if (hovered) 1f else 0f, 16f)
        rowHover[module.name] = nextHover

        if (selected) {
            ui.drawRoundedRect(rect.x, rect.y, rect.w, rect.h, 12f, pal.accentSoft)
            ui.drawRoundedRect(rect.x + 5f, rect.y + 13f, 3f, 16f, 1.5f, pal.accent)
        } else if (nextHover > 0.01f) {
            ui.drawRoundedRect(
                rect.x, rect.y, rect.w, rect.h, 12f,
                withAlpha(pal.accentSofter, (alphaOf(pal.accentSofter) / 255f) * nextHover)
            )
        }

        val nameColor = when {
            selected -> pal.accentDeep
            module.toggle -> pal.ink
            else -> pal.muted2
        }
        val nameW = rect.w - 14f - 24f - (if (module.noSetToggle) 0f else 42f)
        ui.drawText(16, ui.fitText(16, module.name, max(40f, nameW)), rect.x + 14f, rect.cy, nameColor)

        if (module.noSetToggle) {
            ui.drawText(18, "\u203a", rect.right - 18f, rect.cy, if (selected) pal.accentDeep else pal.muted2)
        } else {
            val enabledTarget = if (module.toggle) 1f else 0f
            val anim = switchAnim.getOrPut(module.name) { enabledTarget }
            val progress = screen.approach(anim, enabledTarget, 18f)
            switchAnim[module.name] = progress
            ui.drawSwitchWidget(rect.right - 10f - 32f, rect.cy - 9f, 32f, 18f, progress, pal)
        }
    }

    private fun drawConfigTab(mx: Float, my: Float) {
        val listX = FlatMetrics.CS_X + FlatMetrics.CS_PAD_L
        val listW = 384f
        val detailX = listX + listW + 26f
        val detailW = FlatMetrics.CS_X + FlatMetrics.CS_W - FlatMetrics.CS_PAD_R - detailX
        val bodyTop = FlatMetrics.CS_BODY_TOP
        val bodyBottom = FlatMetrics.CS_BODY_BOTTOM

        ui.drawText(11, Lang.tr("clickgui.clientsetting.config.profiles"), listX + 4f, bodyTop + 10f, pal.muted, 11f * 0.20f)
        val countText = profiles.size.toString()
        val countW = ui.textWidth(11, countText) + 16f
        val countRect = FlatRect(listX + listW - countW - 4f, bodyTop + 0.5f, countW, 19f)
        ui.drawRoundedRect(countRect.x, countRect.y, countRect.w, countRect.h, 9.5f, pal.card)
        ui.drawRoundedOutline(countRect.x, countRect.y, countRect.w, countRect.h, 9.5f, pal.cardBorder, 1f)
        ui.drawTextCentered(11, countText, countRect.cx, countRect.cy, pal.muted)

        val listTop = bodyTop + 34f
        val listViewH = 474f
        val listBottom = listTop + listViewH
        val rowH = 54f
        val gap = 6f
        val contentH = if (profiles.isEmpty()) 0f else profiles.size * rowH + (profiles.size - 1) * gap
        cfgMaxScroll = max(0f, contentH - listViewH)
        cfgScrollTarget = cfgScrollTarget.coerceIn(0f, cfgMaxScroll)
        cfgScroll += (cfgScrollTarget - cfgScroll) * (screen.dt * 20f).coerceIn(0f, 1f)
        cfgScroll = cfgScroll.coerceIn(0f, cfgMaxScroll)

        ui.enableScissor(listX - 4f, listTop - 2f, listW + 8f, listViewH + 4f)
        try {
            for (index in profiles.indices) {
                val name = profiles[index]
                val ry = listTop + index * (rowH + gap) - cfgScroll
                if (ry + rowH < listTop || ry > listBottom) continue
                val rect = FlatRect(listX, ry, listW, rowH)
                val active = name == ConfigManager.activeProfile
                val selected = name == selectedProfile
                val hovered = rect.contains(mx, my) && my >= listTop && my <= listBottom
                if (active) {
                    ui.drawRoundedRect(rect.x, rect.y, rect.w, rect.h, 15f, pal.accentSoft)
                    ui.drawRoundedOutline(rect.x, rect.y, rect.w, rect.h, 15f, 0x4D6C8AF6, 1f)
                } else if (selected) {
                    ui.drawRoundedRect(rect.x, rect.y, rect.w, rect.h, 15f, pal.surface2)
                    ui.drawRoundedOutline(rect.x, rect.y, rect.w, rect.h, 15f, pal.cardBorder, 1f)
                } else {
                    ui.drawRoundedRect(rect.x, rect.y, rect.w, rect.h, 15f, if (hovered) pal.accentSofter else pal.card)
                    ui.drawRoundedOutline(rect.x, rect.y, rect.w, rect.h, 15f, pal.cardBorder, 1f)
                }
                if (active) {
                    ui.drawCircle(rect.x + 18f, rect.cy, 4f, pal.accent)
                    ui.drawCircleOutline(rect.x + 18f, rect.cy, 7.5f, 0x306B8AF6, 1.5f)
                } else {
                    ui.drawCircle(rect.x + 18f, rect.cy, 4f, pal.muted2)
                }
                ui.drawText(16, ui.fitText(16, name, 190f), rect.x + 34f, rect.cy, if (active) pal.accentDeep else pal.ink)
                val meta = if (active) {
                    Lang.tr("clickgui.clientsetting.config.active_meta", ConfigManager.profileModuleCount(name))
                } else {
                    Lang.tr("clickgui.clientsetting.config.modules_meta", ConfigManager.profileModuleCount(name))
                }
                ui.drawTextRight(11, meta, rect.right - 14f, rect.cy, if (active) pal.accentDeep else pal.muted)
            }
        } finally {
            ui.disableScissor()
        }

        val btnY = listTop + listViewH + 14f
        val btnH = 38f
        val btnGap = 8f
        val btnW = (listW - btnGap * 2f) / 3f
        cfgNewRect = FlatRect(listX, btnY, btnW, btnH)
        cfgFolderRect = FlatRect(listX + btnW + btnGap, btnY, btnW, btnH)
        cfgRefreshRect = FlatRect(listX + (btnW + btnGap) * 2f, btnY, btnW, btnH)
        drawActionButton(cfgNewRect, Lang.tr("clickgui.clientsetting.config.new"), true, mx, my, FlatIcons.ADD)
        drawActionButton(cfgFolderRect, Lang.tr("clickgui.clientsetting.config.folder"), false, mx, my, FlatIcons.CLIENT)
        drawActionButton(cfgRefreshRect, Lang.tr("clickgui.clientsetting.config.refresh"), false, mx, my, FlatIcons.SEARCH)

        if (creatingProfile) {
            val inputY = btnY + btnH + 14f
            val inputRect = FlatRect(listX, inputY, listW, 44f)
            ui.drawRoundedRect(inputRect.x - 3f, inputRect.y - 3f, inputRect.w + 6f, inputRect.h + 6f, 14f, withAlpha(pal.accent, 0.12f))
            ui.drawRoundedRect(inputRect.x, inputRect.y, inputRect.w, inputRect.h, 11f, pal.accentSofter)
            ui.drawRoundedOutline(inputRect.x, inputRect.y, inputRect.w, inputRect.h, 11f, pal.accent, 1.5f)
            val textX = inputRect.x + 13f
            val textW = ui.textWidth(15, newName)
            val display = if (newName.isEmpty()) Lang.tr("clickgui.clientsetting.config.new_hint") else newName
            ui.drawText(15, ui.fitText(15, display, inputRect.w - 28f), textX, inputRect.cy, if (newName.isEmpty()) pal.muted2 else pal.ink)
            if ((screen.nowMs / 530L) % 2L == 0L) {
                ui.drawRect(textX + min(textW, inputRect.w - 30f) + 1.5f, inputRect.cy - 9f, 1.5f, 18f, pal.accent)
            }
        }

        val cardH = bodyBottom - bodyTop
        ui.drawSoftShadow(detailX, bodyTop, detailW, cardH, 18f, pal.cardShadowRgb, 0.06f, 3f, 2f, 2)
        ui.drawRoundedRect(detailX, bodyTop, detailW, cardH, 18f, pal.card)
        ui.drawRoundedOutline(detailX, bodyTop, detailW, cardH, 18f, pal.cardBorder, 1f)

        val pad = 22f
        val cx = detailX + pad
        val cy = bodyTop + pad
        val profile = selectedProfile
        val active = profile == ConfigManager.activeProfile
        ui.drawText(24, ui.fitText(24, profile, detailW - pad * 2f - 110f), cx, cy + 14f, pal.ink)
        val chipText = Lang.tr("clickgui.clientsetting.config.current")
        if (active) {
            val chipW = ui.textWidth(11, chipText) + 20f
            val chipX = cx + ui.textWidth(24, ui.fitText(24, profile, detailW - pad * 2f - 110f)) + 12f
            ui.drawRoundedRect(chipX, cy + 2f, chipW, 22f, 11f, pal.accentSoft)
            ui.drawTextCentered(11, chipText, chipX + chipW / 2f, cy + 13f, pal.accentDeep)
        }
        ui.drawText(13, Lang.tr(if (active) "clickgui.clientsetting.config.active_desc" else "clickgui.clientsetting.config.inactive_desc"), cx, cy + 46f, pal.muted)

        val statY = cy + 70f
        val statGap = 10f
        val statW = (detailW - pad * 2f - statGap * 2f) / 3f
        val statH = 64f
        val moduleCount = ConfigManager.profileModuleCount(profile).toString()
        val fileCount = ConfigManager.profileFileCount(profile).toString()
        val updated = if (ConfigManager.profileFileCount(profile) > 0) {
            SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(ConfigManager.profileUpdatedAt(profile)))
        } else "-"
        drawStat(cx, statY, statW, statH, moduleCount, Lang.tr("clickgui.clientsetting.config.modules"))
        drawStat(cx + statW + statGap, statY, statW, statH, fileCount, Lang.tr("clickgui.clientsetting.config.files"))
        drawStat(cx + (statW + statGap) * 2f, statY, statW, statH, updated, Lang.tr("clickgui.clientsetting.config.updated"))

        val actionY = statY + statH + 24f
        cfgActionRects.clear()
        var ax = cx
        val actions = listOf(
            Triple("save", Lang.tr("clickgui.clientsetting.config.save"), true),
            Triple("load", Lang.tr("clickgui.clientsetting.config.load"), false),
            Triple("duplicate", Lang.tr("clickgui.clientsetting.config.duplicate"), false),
            Triple("delete", Lang.tr("clickgui.clientsetting.config.delete"), false)
        )
        for ((id, label, primary) in actions) {
            val w = max(72f, ui.textWidth(13, label) + 34f)
            val rect = FlatRect(ax, actionY, w, 36f)
            cfgActionRects[id] = rect
            drawActionButton(rect, label, primary, mx, my, null)
            ax += w + 8f
        }

        ui.drawRect(cx, bodyBottom - pad - 34f, detailW - pad * 2f, 1f, pal.divider)
        val status = if (statusText != null && screen.nowMs <= statusUntil) statusText else null
        if (status != null) {
            ui.drawText(12, ui.fitText(12, status, detailW - pad * 2f), cx, bodyBottom - pad - 16f, if (statusError) 0xFFD46A6A.toInt() else pal.muted)
        } else {
            ui.drawText(12, ui.fitText(12, Lang.tr("clickgui.clientsetting.config.footer"), detailW - pad * 2f), cx, bodyBottom - pad - 16f, pal.muted)
        }
    }

    private fun drawStat(x: Float, y: Float, w: Float, h: Float, value: String, label: String) {
        ui.drawRoundedRect(x, y, w, h, 12f, pal.surface2)
        ui.drawRoundedOutline(x, y, w, h, 12f, pal.cardBorder, 1f)
        ui.drawText(18, ui.fitText(18, value, w - 20f), x + 12f, y + 21f, pal.ink)
        ui.drawText(10, label, x + 12f, y + 45f, pal.muted, 10f * 0.08f)
    }

    private fun drawActionButton(
        rect: FlatRect, label: String, primary: Boolean, mx: Float, my: Float, icon: String?
    ) {
        val hovered = rect.contains(mx, my)
        if (primary) {
            ui.drawRoundedRect(rect.x, rect.y, rect.w, rect.h, 11f, if (hovered) pal.accentDeep else pal.accent)
            ui.drawTextCentered(13, label, rect.cx, rect.cy, FlatTheme.WHITE)
            if (icon == null) return
            ui.drawIcon(15, icon, rect.x + 18f, rect.cy, FlatTheme.WHITE)
            return
        }
        ui.drawRoundedRect(rect.x, rect.y, rect.w, rect.h, 11f, if (hovered) pal.accentSofter else pal.surface2)
        ui.drawRoundedOutline(rect.x, rect.y, rect.w, rect.h, 11f, if (hovered) pal.accent else pal.cardBorder, 1f)
        val textColor = if (hovered) pal.accentDeep else pal.ink2
        if (icon != null) {
            val textW = ui.textWidth(13, label)
            val totalW = textW + 20f
            val startX = rect.cx - totalW / 2f
            ui.drawIcon(15, icon, startX + 7f, rect.cy, if (hovered) pal.accentDeep else pal.muted)
            ui.drawText(13, label, startX + 20f, rect.cy, textColor)
        } else {
            ui.drawTextCentered(13, label, rect.cx, rect.cy, textColor)
        }
    }

    private fun drawAboutTab(mx: Float, my: Float) {
        val cx = FlatMetrics.CS_X + FlatMetrics.CS_W / 2f
        val logoText = "OXYGEN"
        val logoTracking = 20f * 0.12f
        val textW = ui.textWidth(20, logoText, logoTracking)
        val logoW = textW + 48f
        val logoH = 48f
        val logoX = cx - logoW / 2f
        val logoY = FlatMetrics.CS_BODY_TOP + 64f
        ui.drawSoftShadow(logoX, logoY, logoW, logoH, 14f, pal.accentShadowRgb, 0.24f, 8f, 4f, 4)
        ui.drawRoundedRect(logoX, logoY, logoW, logoH, 14f, pal.accent)
        ui.drawTextCentered(20, logoText, cx, logoY + logoH / 2f, FlatTheme.WHITE, logoTracking)

        val subtitleY = logoY + logoH + 20f
        ui.drawTextCentered(14, Lang.tr("clickgui.clientsetting.about.subtitle"), cx, subtitleY, pal.muted)

        val descY = subtitleY + 32f
        val desc = Lang.tr("clickgui.clientsetting.about.desc")
        val descLines = wrapText(14, desc, 560f)
        var dy = descY
        for (line in descLines) {
            ui.drawTextCentered(14, line, cx, dy, pal.ink2)
            dy += 21f
        }

        val tagsY = dy + 14f
        val tags = listOf(
            Lang.tr("clickgui.clientsetting.about.version") to true,
            Lang.tr("clickgui.clientsetting.about.minecraft") to false,
            Lang.tr("clickgui.clientsetting.about.license_tag") to false
        )
        val tagWidths = tags.map { ui.textWidth(12, it.first) + 28f }
        val tagsTotal = tagWidths.sum() + (tags.size - 1) * 10f
        var tagX = cx - tagsTotal / 2f
        for (i in tags.indices) {
            val (label, accent) = tags[i]
            val w = tagWidths[i]
            ui.drawRoundedRect(tagX, tagsY, w, 30f, 15f, if (accent) pal.accentSoft else pal.surface2)
            if (!accent) ui.drawRoundedOutline(tagX, tagsY, w, 30f, 15f, pal.cardBorder, 1f)
            ui.drawTextCentered(12, label, tagX + w / 2f, tagsY + 15f, if (accent) pal.accentDeep else pal.ink2)
            tagX += w + 10f
        }

        val linksY = tagsY + 46f
        val links = listOf(
            "github" to Lang.tr("clickgui.clientsetting.about.github"),
            "license" to Lang.tr("clickgui.clientsetting.about.license"),
            "docs" to Lang.tr("clickgui.clientsetting.about.docs")
        )
        val linkWidths = links.map { ui.textWidth(13, it.second) + 44f }
        val linksTotal = linkWidths.sum() + (links.size - 1) * 12f
        var lx = cx - linksTotal / 2f
        aboutLinkRects.clear()
        for (i in links.indices) {
            val (id, label) = links[i]
            val w = linkWidths[i]
            val rect = FlatRect(lx, linksY, w, 40f)
            aboutLinkRects[id] = rect
            val hovered = rect.contains(mx, my)
            val hover = aboutLinkHover.getOrPut(id) { 0f }
            val next = screen.approach(hover, if (hovered) 1f else 0f, 16f)
            aboutLinkHover[id] = next
            ui.drawSoftShadow(lx, linksY, w, 40f, 12f, pal.cardShadowRgb, 0.06f + 0.04f * next, 3f, 2f, 2)
            ui.drawRoundedRect(lx, linksY, w, 40f, 12f, if (hovered) pal.accentSofter else pal.card)
            ui.drawRoundedOutline(lx, linksY, w, 40f, 12f, if (hovered) pal.accent else pal.cardBorder, 1f)
            ui.drawText(13, label, lx + 18f, linksY + 20f, if (hovered) pal.accentDeep else pal.ink)
            ui.drawText(15, "\u203a", lx + w - 20f, linksY + 20f, if (hovered) pal.accentDeep else pal.muted)
            lx += w + 12f
        }

        val footY = linksY + 76f
        ui.drawTextCentered(11, Lang.tr("clickgui.clientsetting.about.foot"), cx, footY, pal.muted2, 11f * 0.10f)
    }

    private fun wrapText(size: Int, text: String, maxWidth: Float): List<String> {
        if (ui.textWidth(size, text) <= maxWidth) return listOf(text)
        val lines = ArrayList<String>()
        var current = StringBuilder()
        for (ch in text) {
            val candidate = current.toString() + ch
            if (ui.textWidth(size, candidate) > maxWidth && current.isNotEmpty()) {
                lines.add(current.toString())
                current = StringBuilder().append(ch)
            } else {
                current.append(ch)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (currentTab == ClientSettingTab.CLIENT && screen.settingsPanel.hasOpenOverlay()) {
            if (screen.settingsPanel.mouseClicked(mx, my, button)) return true
        }
        if (button == 0) {
            for (i in tabs.indices) {
                if (tabRects[i].contains(mx, my, 2f)) {
                    setTab(tabs[i])
                    return true
                }
            }
        }
        return when (currentTab) {
            ClientSettingTab.CLIENT -> mouseClickedClient(mx, my, button)
            ClientSettingTab.CONFIG -> mouseClickedConfig(mx, my, button)
            ClientSettingTab.ABOUT -> mouseClickedAbout(mx, my, button)
        }
    }

    private fun mouseClickedClient(mx: Float, my: Float, button: Int): Boolean {
        val listX = FlatMetrics.CS_LIST_X
        val listW = FlatMetrics.CS_LIST_W
        val listTop = FlatMetrics.CS_BODY_TOP + 34f
        val listBottom = FlatMetrics.CS_BODY_BOTTOM
        if (button == 0 && maxScrollNow > 0.5f && barHit.contains(mx, my)) {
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
        if (mx >= listX && mx <= listX + listW && my >= listTop && my <= listBottom) {
            for (row in visibleRows) {
                if (!row.rect.contains(mx, my)) continue
                if (button == 0) {
                    val module = row.module
                    val switchLeft = row.rect.right - 10f - 32f
                    if (!module.noSetToggle && mx >= switchLeft - 4f) {
                        screen.toggleModule(module)
                    } else {
                        screen.selectModule(module)
                    }
                }
                return true
            }
            return true
        }
        if (button == 0) {
            return screen.settingsPanel.mouseClicked(mx, my, button)
        }
        return false
    }

    private fun mouseClickedConfig(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return isInPage(mx, my)
        if (creatingProfile) {
            return true
        }
        if (cfgNewRect.contains(mx, my)) {
            creatingProfile = true
            newName = ""
            newNameBuffer.setCaret(0)
            screen.focusText(null)
            return true
        }
        if (cfgFolderRect.contains(mx, my)) {
            ConfigManager.openProfilesFolder()
            return true
        }
        if (cfgRefreshRect.contains(mx, my)) {
            refreshProfiles()
            return true
        }
        val listTop = FlatMetrics.CS_BODY_TOP + 34f
        val listH = 474f
        val listX = FlatMetrics.CS_X + FlatMetrics.CS_PAD_L
        val listW = 384f
        if (mx >= listX && mx <= listX + listW && my >= listTop && my <= listTop + listH) {
            val index = ((my - listTop + cfgScroll) / 60f).toInt()
            if (index in profiles.indices) {
                val rowRectTop = listTop + index * 60f - cfgScroll
                val rowH = 54f
                if (my >= rowRectTop && my <= rowRectTop + rowH) {
                    selectedProfile = profiles[index]
                    statusText = null
                    return true
                }
            }
            return true
        }
        for ((id, rect) in cfgActionRects) {
            if (rect.contains(mx, my)) {
                handleConfigAction(id)
                return true
            }
        }
        return isInPage(mx, my)
    }

    private fun handleConfigAction(id: String) {
        val profile = selectedProfile
        when (id) {
            "save" -> {
                val ok = ConfigManager.saveProfile(profile)
                refreshProfiles()
                setStatus(if (ok) Lang.tr("clickgui.clientsetting.config.saved", profile) else Lang.tr("clickgui.clientsetting.config.error"), !ok)
            }
            "load" -> {
                val ok = ConfigManager.loadProfile(profile)
                refreshProfiles()
                screen.onConfigReloaded()
                setStatus(if (ok) Lang.tr("clickgui.clientsetting.config.loaded", profile) else Lang.tr("clickgui.clientsetting.config.error"), !ok)
            }
            "duplicate" -> {
                val newNameCandidate = ConfigManager.uniqueDuplicateName(profile)
                val ok = ConfigManager.duplicateProfile(profile, newNameCandidate)
                refreshProfiles()
                if (ok) selectedProfile = newNameCandidate
                setStatus(if (ok) Lang.tr("clickgui.clientsetting.config.duplicated", newNameCandidate) else Lang.tr("clickgui.clientsetting.config.error"), !ok)
            }
            "delete" -> {
                if (profile == ConfigManager.DEFAULT_PROFILE || profile == ConfigManager.activeProfile) {
                    setStatus(Lang.tr("clickgui.clientsetting.config.cannot_delete"), true)
                    return
                }
                val ok = ConfigManager.deleteProfile(profile)
                if (ok) {
                    refreshProfiles()
                    selectedProfile = if (profiles.contains(ConfigManager.activeProfile)) ConfigManager.activeProfile else ConfigManager.DEFAULT_PROFILE
                    setStatus(Lang.tr("clickgui.clientsetting.config.deleted", profile), false)
                } else {
                    setStatus(Lang.tr("clickgui.clientsetting.config.cannot_delete"), true)
                }
            }
        }
    }

    private fun confirmNewProfile() {
        val name = newName.trim()
        if (!ConfigManager.isValidName(name)) {
            setStatus(Lang.tr("clickgui.clientsetting.config.invalid_name"), true)
            return
        }
        if (profiles.any { it.equals(name, ignoreCase = true) }) {
            setStatus(Lang.tr("clickgui.clientsetting.config.name_exists"), true)
            return
        }
        if (ConfigManager.createProfile(name)) {
            refreshProfiles()
            selectedProfile = profiles.firstOrNull { it.equals(name, ignoreCase = true) } ?: ConfigManager.DEFAULT_PROFILE
            creatingProfile = false
            newName = ""
            setStatus(Lang.tr("clickgui.clientsetting.config.created", name), false)
        } else {
            setStatus(Lang.tr("clickgui.clientsetting.config.error"), true)
        }
    }

    private fun mouseClickedAbout(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return isInPage(mx, my)
        for ((id, rect) in aboutLinkRects) {
            if (rect.contains(mx, my)) {
                when (id) {
                    "github" -> openUrl("https://github.com/TheRainbow233/Oxygen")
                    "license" -> openFile(File(System.getProperty("user.dir"), "LICENSE"))
                    "docs" -> openFile(File(System.getProperty("user.dir"), "README.md"))
                }
                return true
            }
        }
        return isInPage(mx, my)
    }

    private fun openUrl(url: String) {
        Thread {
            try {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().browse(URI(url))
                }
            } catch (_: Exception) {
            }
        }.apply { isDaemon = true; start() }
    }

    private fun openFile(file: File) {
        try {
            if (file.isFile && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file)
            }
        } catch (_: Exception) {
        }
    }

    private fun isInPage(mx: Float, my: Float): Boolean =
        mx >= FlatMetrics.CS_X && mx <= FlatMetrics.CS_X + FlatMetrics.CS_W &&
                my >= FlatMetrics.CS_Y && my <= FlatMetrics.CS_Y + FlatMetrics.CS_H

    private fun setStatus(text: String, error: Boolean) {
        statusText = text
        statusError = error
        statusUntil = screen.nowMs + 4200L
    }

    fun mouseReleased(button: Int) {
        if (currentTab == ClientSettingTab.CLIENT) {
            barDrag = false
            screen.settingsPanel.mouseReleased(button)
        }
    }

    fun mouseScrolled(mx: Float, my: Float, amount: Float): Boolean {
        if (currentTab == ClientSettingTab.CLIENT) {
            val listX = FlatMetrics.CS_LIST_X
            val listW = FlatMetrics.CS_LIST_W
            val listTop = FlatMetrics.CS_BODY_TOP + 34f
            if (mx >= listX && mx <= listX + listW && my >= listTop && my <= FlatMetrics.CS_BODY_BOTTOM) {
                val maxScroll = max(0f, contentHeight - viewportHeight)
                if (maxScroll > 0.5f) {
                    scrollTarget = (scrollTarget - amount * 48f).coerceIn(0f, maxScroll)
                    return true
                }
            }
            return screen.settingsPanel.mouseScrolled(mx, my, amount)
        }
        if (currentTab == ClientSettingTab.CONFIG) {
            val listX = FlatMetrics.CS_X + FlatMetrics.CS_PAD_L
            val listW = 384f
            val listTop = FlatMetrics.CS_BODY_TOP + 34f
            if (mx >= listX && mx <= listX + listW && my >= listTop && my <= listTop + 474f && cfgMaxScroll > 0.5f) {
                cfgScrollTarget = (cfgScrollTarget - amount * 56f).coerceIn(0f, cfgMaxScroll)
                return true
            }
        }
        return isInPage(mx, my)
    }

    fun keyTyped(typedChar: Char, keyCode: Int): Boolean {
        if (currentTab == ClientSettingTab.CONFIG && creatingProfile) {
            return when (newNameBuffer.handleKey(typedChar, keyCode)) {
                FlatTextBuffer.Result.ENTER -> {
                    confirmNewProfile()
                    true
                }
                FlatTextBuffer.Result.ESCAPE -> {
                    creatingProfile = false
                    newName = ""
                    true
                }
                FlatTextBuffer.Result.CONSUMED -> true
                FlatTextBuffer.Result.NOT_HANDLED -> false
            }
        }
        return false
    }
}
