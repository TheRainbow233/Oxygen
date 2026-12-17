package org.oxygen.gui.clickgui.flat

import org.oxygen.module.Module
import org.oxygen.utils.Lang
import org.oxygen.utils.Message
import org.lwjgl.input.Keyboard
import java.util.Locale
import kotlin.math.max

internal class FlatModuleList(private val screen: FlatClickGui) : FlatTextEditor {

    private val ui get() = screen.ui
    private val pal get() = screen.palette

    private data class RowHit(val module: Module, val rect: FlatRect)

    private var searchText = ""
    private var searchFocused = false
    private val buffer = FlatTextBuffer(40, { searchText }, { searchText = it })
    private var textScroll = 0f

    private var scroll = 0f
    private var scrollTarget = 0f
    private var contentHeight = 0f
    private var viewportHeight = 0f

    private val rowHover = HashMap<String, Float>()
    private val switchAnim = HashMap<String, Float>()
    private val visibleRows = ArrayList<RowHit>()

    private var searchRect = FlatRect(0f, 0f, 0f, 0f)

    private var bindingModule: Module? = null

    private var barDrag = false
    private var barGrabOffset = 0f
    private var barHit = FlatRect(0f, 0f, 0f, 0f)
    private var thumbHit = FlatRect(0f, 0f, 0f, 0f)
    private var maxScrollNow = 0f

    fun reset() {
        searchText = ""
        searchFocused = false
        buffer.setCaret(0)
        textScroll = 0f
        scroll = 0f
        scrollTarget = 0f
        barDrag = false
        bindingModule = null
        rowHover.clear()
        switchAnim.clear()
        visibleRows.clear()
    }

    fun onCategoryChanged() {
        scroll = 0f
        scrollTarget = 0f
        barDrag = false
        bindingModule = null
        rowHover.clear()
        visibleRows.clear()
    }

    fun cancelBinding() {
        bindingModule = null
    }

    fun keyTyped(keyCode: Int): Boolean {
        val target = bindingModule ?: return false
        if (keyCode == Keyboard.KEY_NONE) return true
        if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_DELETE) {
            target.keyCode = Keyboard.KEY_NONE
            Message.tellPlayer("Bind", "Unbound " + target.name)
        } else {
            target.keyCode = keyCode
            Message.tellPlayer("Bind", target.name + " has been bound to " + Keyboard.getKeyName(keyCode))
        }
        bindingModule = null
        return true
    }

    fun focusSearch() {
        screen.focusText(this)
        searchFocused = true
        buffer.moveCaretToEnd()
    }

    override fun containsVirtual(mx: Float, my: Float): Boolean = searchRect.contains(mx, my)

    override fun onKeyTyped(typedChar: Char, keyCode: Int): Boolean {
        if (!searchFocused) return false
        return when (buffer.handleKey(typedChar, keyCode)) {
            FlatTextBuffer.Result.CONSUMED -> true
            FlatTextBuffer.Result.ESCAPE, FlatTextBuffer.Result.ENTER -> {
                screen.focusText(null)
                true
            }
            FlatTextBuffer.Result.NOT_HANDLED -> false
        }
    }

    override fun onFocusLost() {
        searchFocused = false
    }

    fun mouseScrolled(mx: Float, my: Float, amount: Float): Boolean {
        val colX = FlatMetrics.WIN_X + FlatMetrics.SIDEBAR_W
        if (mx < colX || mx > colX + FlatMetrics.MODULES_W) return false
        if (my < FlatMetrics.MOD_LIST_TOP || my > FlatMetrics.MOD_LIST_BOTTOM) return false
        val maxScroll = max(0f, contentHeight - viewportHeight)
        scrollTarget = (scrollTarget - amount * 54f).coerceIn(0f, maxScroll)
        return true
    }

    fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button == 0 && searchRect.contains(mx, my, 2f)) {
            bindingModule = null
            screen.focusText(this)
            searchFocused = true
            buffer.moveCaretToEnd()
            return true
        }
        if (bindingModule != null) {
            bindingModule = null
        }
        if (maxScrollNow > 0.5f && barHit.contains(mx, my)) {
            if (thumbHit.contains(mx, my)) {
                barGrabOffset = my - thumbHit.y
            } else {
                barGrabOffset = thumbHit.h / 2f
                val usable = max(1f, viewportHeight - thumbHit.h)
                val ratio = ((my - barGrabOffset - FlatMetrics.MOD_LIST_TOP) / usable).coerceIn(0f, 1f)
                scrollTarget = ratio * maxScrollNow
                scroll = scrollTarget
            }
            barDrag = true
            return true
        }
        for (row in visibleRows) {
            if (!row.rect.contains(mx, my)) continue
            val module = row.module
            if (button == 0) {
                val switchLeft = row.rect.right - 11f - 32f
                if (mx >= switchLeft - 4f) {
                    screen.toggleModule(module)
                } else {
                    screen.selectModule(module)
                }
            } else if (button == 1) {
                screen.toggleModule(module)
            } else if (button == 2) {
                screen.focusText(null)
                bindingModule = module
            }
            return true
        }
        val colX = FlatMetrics.WIN_X + FlatMetrics.SIDEBAR_W
        if (mx >= colX && mx <= colX + FlatMetrics.MODULES_W &&
            my >= FlatMetrics.MOD_LIST_TOP && my <= FlatMetrics.MOD_LIST_BOTTOM
        ) {
            return true
        }
        return false
    }

    fun draw(mx: Float, my: Float) {
        val pal = pal
        val colX = FlatMetrics.WIN_X + FlatMetrics.SIDEBAR_W
        val right = colX + FlatMetrics.MODULES_W - 18f

        drawSearchBox(mx, my)

        val filtered = filteredModules()
        val headCy = FlatMetrics.WIN_Y + 100f
        val title = screen.currentCategory.type.uppercase(Locale.ROOT) + " MODULES"
        ui.drawText(11, title, colX + 26f, headCy, pal.muted, 11f * 0.20f)

        val countText = filtered.size.toString()
        val countW = ui.textWidth(11, countText) + 16f
        val pillRect = FlatRect(right - 6f - countW, headCy - 8.5f, countW, 17f)
        ui.drawRoundedRect(pillRect.x, pillRect.y, pillRect.w, pillRect.h, 8.5f, pal.card)
        ui.drawRoundedOutline(pillRect.x, pillRect.y, pillRect.w, pillRect.h, 8.5f, pal.cardBorder, 1f)
        ui.drawTextCentered(11, countText, pillRect.cx, headCy, pal.muted)

        val listTop = FlatMetrics.MOD_LIST_TOP
        val viewportBottom = FlatMetrics.MOD_LIST_BOTTOM
        val viewportH = viewportBottom - listTop
        viewportHeight = viewportH
        contentHeight = if (filtered.isEmpty()) 0f
        else filtered.size * FlatMetrics.MOD_ROW_H + (filtered.size - 1) * FlatMetrics.MOD_ROW_GAP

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

        visibleRows.clear()
        val listHoverAllowed = my >= listTop && my <= viewportBottom &&
                mx >= colX && mx <= colX + FlatMetrics.MODULES_W
        ui.enableScissor(colX, listTop, FlatMetrics.MODULES_W, viewportH)
        try {
            if (filtered.isEmpty()) {
                val hint = Lang.tr(if (searchText.isBlank()) "clickgui.modules.empty_category" else "clickgui.modules.no_match")
                ui.drawTextCentered(15, hint, colX + FlatMetrics.MODULES_W / 2f - 9f, listTop + 46f, pal.muted)
            }
            for (index in filtered.indices) {
                val module = filtered[index]
                val ry = listTop + index * (FlatMetrics.MOD_ROW_H + FlatMetrics.MOD_ROW_GAP) - scroll
                if (ry + FlatMetrics.MOD_ROW_H < listTop || ry > viewportBottom) continue
                val rect = FlatRect(FlatMetrics.MOD_LIST_X, ry, FlatMetrics.MOD_ROW_W, FlatMetrics.MOD_ROW_H)
                visibleRows.add(RowHit(module, rect))
                drawModuleRow(module, rect, mx, my, listHoverAllowed)
            }
        } finally {
            ui.disableScissor()
        }

        if (maxScroll > 0.5f) {
            val trackX = colX + FlatMetrics.MODULES_W - 7f - 4f
            val thumbY = listTop + (scroll / maxScroll) * usable
            barHit = FlatRect(trackX - 5f, listTop, 14f, viewportH)
            thumbHit = FlatRect(trackX - 5f, thumbY, 14f, thumbH)
            val active = barDrag || barHit.contains(mx, my)
            ui.drawRoundedRect(trackX, thumbY, 4f, thumbH, 2f, scaleAlpha(pal.scroll, if (active) 1f else 0.75f))
        } else {
            barHit = FlatRect(0f, 0f, 0f, 0f)
            thumbHit = FlatRect(0f, 0f, 0f, 0f)
        }
    }

    fun mouseReleased(button: Int) {
        barDrag = false
    }

    private fun drawSearchBox(mx: Float, my: Float) {
        val pal = pal
        val x = FlatMetrics.SEARCH_X
        val y = FlatMetrics.SEARCH_Y
        val w = FlatMetrics.SEARCH_W
        val h = FlatMetrics.SEARCH_H
        val rect = FlatRect(x, y, w, h)
        searchRect = rect
        val cy = rect.cy

        if (searchFocused) {
            ui.drawRoundedRect(x - 3f, y - 3f, w + 6f, h + 6f, 17f, withAlpha(pal.accent, 0.12f))
            ui.drawRoundedRect(x, y, w, h, 14f, pal.accentSofter)
            ui.drawRoundedOutline(x, y, w, h, 14f, pal.accent, 1.5f)
        } else {
            ui.drawRoundedRect(x, y, w, h, 14f, pal.surface2)
            ui.drawRoundedOutline(x, y, w, h, 14f, pal.cardBorder, 1f)
        }

        ui.drawIcon(25, FlatIcons.SEARCH, x + 14f + 12.5f, cy, if (searchFocused) pal.accentDeep else pal.muted)

        val textX = x + 49f
        val centerCy = cy

        var maxTextW = w - 49f - 12f
        if (searchText.isEmpty()) {
            val chipText = "Ctrl F"
            val chipW = ui.textWidth(11, chipText, 11f * 0.06f) + 16f
            val chipH = 20f
            val chipX = x + w - 12f - chipW
            val chipY = cy - chipH / 2f
            ui.drawRoundedRect(chipX, chipY, chipW, chipH, 7f, pal.card)
            ui.drawRoundedOutline(chipX, chipY, chipW, chipH, 7f, pal.cardBorder, 1f)
            ui.drawTextCentered(11, chipText, chipX + chipW / 2f, cy, pal.muted, 11f * 0.06f)
            maxTextW = chipX - 8f - textX
        }

        if (searchText.isEmpty()) {
            ui.drawText(16, Lang.tr("clickgui.search.modules"), textX, centerCy, pal.muted, 0.5f)
            if (searchFocused && blink()) {
                ui.drawRect(textX, centerCy - 9f, 1.5f, 18f, pal.accent)
            }
            return
        }

        val caretIndex = buffer.caret.coerceIn(0, searchText.length)
        val caretW = ui.textWidth(16, searchText.substring(0, caretIndex))
        val totalW = ui.textWidth(16, searchText)
        if (caretW - textScroll > maxTextW) textScroll = caretW - maxTextW
        if (caretW < textScroll) textScroll = caretW
        textScroll = textScroll.coerceIn(0f, max(0f, totalW - maxTextW))

        ui.enableScissor(textX, y + 6f, maxTextW, h - 12f)
        try {
            ui.drawText(16, searchText, textX - textScroll, centerCy, pal.ink)
            if (searchFocused && blink()) {
                ui.drawRect(textX - textScroll + caretW + 1f, centerCy - 9f, 1.5f, 18f, pal.accent)
            }
        } finally {
            ui.disableScissor()
        }
    }

    private fun drawModuleRow(module: Module, rect: FlatRect, mx: Float, my: Float, hoverAllowed: Boolean) {
        val pal = pal
        val selected = screen.selectedModule === module
        val hovered = hoverAllowed && rect.contains(mx, my)
        val hover = rowHover.getOrPut(module.name) { 0f }
        val nextHover = screen.approach(hover, if (hovered) 1f else 0f, 16f)
        rowHover[module.name] = nextHover

        if (selected) {
            ui.drawRoundedRect(rect.x, rect.y, rect.w, rect.h, 13f, pal.accentSoft)
            ui.drawRoundedRect(rect.x + 6f, rect.y + 14f, 3f, 18f, 1.5f, pal.accent)
        } else if (nextHover > 0.01f) {
            ui.drawRoundedRect(
                rect.x, rect.y, rect.w, rect.h, 13f,
                withAlpha(pal.accentSofter, (alphaOf(pal.accentSofter) / 255f) * nextHover)
            )
        }

        val nameColor = when {
            selected -> pal.accentDeep
            module.toggle -> pal.ink
            else -> pal.muted2
        }
        val swX = rect.right - 11f - 32f
        val swY = rect.cy - 9f

        val binding = bindingModule === module
        val keyCode = module.keyCode
        val showBadge = binding || keyCode != Keyboard.KEY_NONE
        var badgeX = swX - 8f
        if (showBadge) {
            val badgeText = if (binding) "..." else (Keyboard.getKeyName(keyCode) ?: "")
            val tracking = 11f * 0.04f
            val badgeW = max(24f, ui.textWidth(11, badgeText, tracking) + 14f)
            val badgeH = 18f
            badgeX = swX - 8f - badgeW
            val badgeY = rect.cy - badgeH / 2f
            ui.drawRoundedRect(
                badgeX, badgeY, badgeW, badgeH, 7f,
                if (binding) pal.accentSoft else pal.card
            )
            ui.drawRoundedOutline(
                badgeX, badgeY, badgeW, badgeH, 7f,
                if (binding) pal.accent else pal.cardBorder, 1f
            )
            ui.drawTextCentered(
                11, badgeText, badgeX + badgeW / 2f, rect.cy,
                if (binding) pal.accentDeep else pal.muted, tracking
            )
        }

        val maxNameW = (if (showBadge) badgeX - 8f else swX - 8f) - (rect.x + 16f)
        val name = ui.fitText(17, module.name, maxNameW)
        ui.drawText(17, name, rect.x + 16f, rect.cy, nameColor)

        val enabledTarget = if (module.toggle) 1f else 0f
        val anim = switchAnim.getOrPut(module.name) { enabledTarget }
        val progress = screen.approach(anim, enabledTarget, 18f)
        switchAnim[module.name] = progress
        ui.drawSwitchWidget(swX, swY, 32f, 18f, progress, pal, if (module.noSetToggle) 0.45f else 1f)
    }

    private fun filteredModules(): List<Module> {
        val all = screen.modulesOf(screen.currentCategory)
        val query = searchText.trim()
        if (query.isEmpty()) return all
        return all.filter { it.name.contains(query, ignoreCase = true) }
    }

    private fun blink(): Boolean = (screen.nowMs / 530L) % 2L == 0L
}
