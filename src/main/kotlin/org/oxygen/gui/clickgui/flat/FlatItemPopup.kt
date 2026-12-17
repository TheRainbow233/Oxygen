package org.oxygen.gui.clickgui.flat

import org.oxygen.module.setting.ItemSetting
import org.oxygen.module.setting.ItemType
import org.oxygen.utils.Lang
import net.minecraft.item.ItemStack
import org.lwjgl.input.Keyboard
import java.util.Locale
import kotlin.math.max

internal class FlatItemPopup(
    private val screen: FlatClickGui,
    private val set: ItemSetting
) : FlatPopup {

    private val ui get() = screen.ui
    private val pal get() = screen.palette

    private val panelW = 768f
    private val panelH = 616f
    private val panelX = (FlatMetrics.STAGE_W - panelW) / 2f
    private val panelY = (FlatMetrics.STAGE_H - panelH) / 2f
    private val panelRect = FlatRect(panelX, panelY, panelW, panelH)

    private val padX = 26f
    private val headCy = panelY + 39f
    private val searchRect = FlatRect(panelX + 26f, panelY + 70f, panelW - 52f, 42f)
    private val colsTop = panelY + 130f
    private val colHeadCy = colsTop + 8f
    private val listTop = panelY + 157f
    private val listBottom = panelY + 568f
    private val footerCy = panelY + 586f
    private val colW = 348f
    private val col1X = panelX + 26f
    private val col2X = col1X + colW + 20f
    private val dividerX = col1X + colW + 10f
    private val rowH = 54f
    private val rowGap = 7f

    private data class ItemHit(val stack: ItemStack, val rect: FlatRect)

    private var searchText = ""
    private var searchFocused = true
    private val buffer = FlatTextBuffer(40, { searchText }, { searchText = it })
    private var searchScroll = 0f

    private var availScroll = 0f
    private var availTarget = 0f
    private var availContentH = 0f
    private var selScroll = 0f
    private var selTarget = 0f
    private var selContentH = 0f

    private val btnHover = HashMap<String, Float>()
    private val availHits = ArrayList<ItemHit>()
    private val selHits = ArrayList<ItemHit>()

    private var availDrag = false
    private var availGrab = 0f
    private var availBarHit = FlatRect(0f, 0f, 0f, 0f)
    private var availThumbHit = FlatRect(0f, 0f, 0f, 0f)
    private var availMaxNow = 0f
    private var selDrag = false
    private var selGrab = 0f
    private var selBarHit = FlatRect(0f, 0f, 0f, 0f)
    private var selThumbHit = FlatRect(0f, 0f, 0f, 0f)
    private var selMaxNow = 0f

    init {
        buffer.setCaret(0)
    }

    override fun draw(mx: Float, my: Float) {
        val pal = pal
        ui.drawSoftShadow(panelX, panelY, panelW, panelH, 26f, pal.windowShadowRgb, 0.36f, 16f, 6f, 8)
        ui.drawRoundedRect(panelX, panelY, panelW, panelH, 26f, pal.window)
        ui.drawRoundedOutline(panelX, panelY, panelW, panelH, 26f, pal.windowBorder, 1f)
        ui.drawRoundedOutline(panelX + 1f, panelY + 1f, panelW - 2f, panelH - 2f, 25f, pal.cardBorder, 0.8f)

        val allItems = ItemSetting.all(set.type)
        val selected = set.value
        val selectedKeys = HashSet<String>()
        for (stack in selected) selectedKeys.add(keyOf(stack))
        val query = searchText.trim().lowercase(Locale.ROOT)
        val available = ArrayList<ItemStack>()
        for (stack in allItems) {
            if (selectedKeys.contains(keyOf(stack))) continue
            if (query.isEmpty() || matches(stack, query)) {
                available.add(stack)
            }
        }

        drawHeader(selected.size, allItems.size)
        drawSearchBox()

        val headFontTracking = 11f * 0.20f
        ui.drawText(11, "AVAILABLE", col1X + 3f, colHeadCy, pal.muted, headFontTracking)
        drawCountPill(available.size, col1X + colW - 3f, colHeadCy)
        ui.drawText(11, "SELECTED", col2X + 3f, colHeadCy, pal.muted, headFontTracking)
        drawCountPill(selected.size, col2X + colW - 3f, colHeadCy)

        ui.drawRect(dividerX, colsTop, 1f, listBottom - colsTop, pal.divider)

        val listH = listBottom - listTop
        availContentH = if (available.isEmpty()) 0f else available.size * rowH + (available.size - 1) * rowGap
        val availMax = max(0f, availContentH - listH)
        availMaxNow = availMax
        availTarget = availTarget.coerceIn(0f, availMax)
        val availThumbH = if (availMax > 0.5f) max(36f, listH * listH / availContentH) else 0f
        val availUsable = max(1f, listH - availThumbH)
        if (availDrag && availMax > 0.5f) {
            val ratio = ((my - availGrab - listTop) / availUsable).coerceIn(0f, 1f)
            availTarget = ratio * availMax
            availScroll = availTarget
        } else {
            availScroll += (availTarget - availScroll) * (screen.dt * 20f).coerceIn(0f, 1f)
            availScroll = availScroll.coerceIn(0f, availMax)
        }

        availHits.clear()
        ui.enableScissor(col1X, listTop, colW, listH)
        try {
            if (available.isEmpty()) {
                val hint = Lang.tr(if (query.isEmpty()) "clickgui.item.empty" else "clickgui.item.no_match")
                ui.drawTextCentered(14, hint, col1X + colW / 2f, listTop + 80f, pal.muted)
            }
            for (i in available.indices) {
                val ry = listTop + i * (rowH + rowGap) - availScroll
                if (ry + rowH < listTop || ry > listBottom) continue
                val rect = FlatRect(col1X, ry, colW, rowH)
                val stack = available[i]
                availHits.add(ItemHit(stack, rect))
                val hovered = rect.contains(mx, my) && my >= listTop && my <= listBottom
                drawItemRow(stack, rect, false, hovered)
            }
        } finally {
            ui.disableScissor()
        }
        if (availMax > 0.5f) {
            val bx = col1X + colW - 4f
            val thumbY = listTop + (availScroll / availMax) * availUsable
            availBarHit = FlatRect(bx - 5f, listTop, 14f, listH)
            availThumbHit = FlatRect(bx - 5f, thumbY, 14f, availThumbH)
            val active = availDrag || availBarHit.contains(mx, my)
            ui.drawRoundedRect(bx, thumbY, 4f, availThumbH, 2f, scaleAlpha(pal.scroll, if (active) 1f else 0.75f))
        } else {
            availBarHit = FlatRect(0f, 0f, 0f, 0f)
            availThumbHit = FlatRect(0f, 0f, 0f, 0f)
        }

        selContentH = if (selected.isEmpty()) 0f else selected.size * rowH + (selected.size - 1) * rowGap
        val selMax = max(0f, selContentH - listH)
        selMaxNow = selMax
        selTarget = selTarget.coerceIn(0f, selMax)
        val selThumbH = if (selMax > 0.5f) max(36f, listH * listH / selContentH) else 0f
        val selUsable = max(1f, listH - selThumbH)
        if (selDrag && selMax > 0.5f) {
            val ratio = ((my - selGrab - listTop) / selUsable).coerceIn(0f, 1f)
            selTarget = ratio * selMax
            selScroll = selTarget
        } else {
            selScroll += (selTarget - selScroll) * (screen.dt * 20f).coerceIn(0f, 1f)
            selScroll = selScroll.coerceIn(0f, selMax)
        }

        selHits.clear()
        ui.enableScissor(col2X, listTop, colW, listH)
        try {
            if (selected.isEmpty()) {
                val emptyH = 180f
                ui.drawRoundedRect(col2X, listTop, colW, emptyH, 13f, withAlpha(pal.card, 0.45f))
                ui.drawRoundedOutline(col2X, listTop, colW, emptyH, 13f, pal.cardBorder, 1f)
                val midY = listTop + emptyH / 2f
                ui.drawIcon(28, FlatIcons.REMOVE, col2X + colW / 2f, midY - 16f, pal.muted2)
                ui.drawTextCentered(13, Lang.tr("clickgui.item.none_selected"), col2X + colW / 2f, midY + 14f, pal.muted)
            }
            for (i in selected.indices) {
                val ry = listTop + i * (rowH + rowGap) - selScroll
                if (ry + rowH < listTop || ry > listBottom) continue
                val rect = FlatRect(col2X, ry, colW, rowH)
                val stack = selected[i]
                selHits.add(ItemHit(stack, rect))
                val hovered = rect.contains(mx, my) && my >= listTop && my <= listBottom
                drawItemRow(stack, rect, true, hovered)
            }
        } finally {
            ui.disableScissor()
        }
        if (selMax > 0.5f) {
            val bx = col2X + colW - 4f
            val thumbY = listTop + (selScroll / selMax) * selUsable
            selBarHit = FlatRect(bx - 5f, listTop, 14f, listH)
            selThumbHit = FlatRect(bx - 5f, thumbY, 14f, selThumbH)
            val active = selDrag || selBarHit.contains(mx, my)
            ui.drawRoundedRect(bx, thumbY, 4f, selThumbH, 2f, scaleAlpha(pal.scroll, if (active) 1f else 0.75f))
        } else {
            selBarHit = FlatRect(0f, 0f, 0f, 0f)
            selThumbHit = FlatRect(0f, 0f, 0f, 0f)
        }

        var lx = panelX + padX
        val boxSize = 20f
        val boxY = footerCy - boxSize / 2f
        ui.drawRoundedRect(lx, boxY, boxSize, boxSize, 7f, pal.accentSoft)
        ui.drawIcon(16, FlatIcons.ADD, lx + boxSize / 2f, footerCy, pal.accentDeep)
        ui.drawText(12, Lang.tr("clickgui.item.add_selected"), lx + boxSize + 5f, footerCy, pal.muted2)
        lx += boxSize + 5f + ui.textWidth(12, Lang.tr("clickgui.item.add_selected")) + 14f
        ui.drawRoundedRect(lx, boxY, boxSize, boxSize, 7f, pal.card)
        ui.drawRoundedOutline(lx, boxY, boxSize, boxSize, 7f, pal.cardBorder, 1f)
        ui.drawIcon(16, FlatIcons.REMOVE, lx + boxSize / 2f, footerCy, pal.muted)
        ui.drawText(12, Lang.tr("clickgui.item.remove_selected"), lx + boxSize + 5f, footerCy, pal.muted2)
        ui.drawTextRight(12, Lang.tr("clickgui.item.footer_hint", if (set.type == ItemType.BLOCK) "Blocks" else "Items"), panelX + panelW - padX, footerCy, pal.muted2)
    }

    private fun drawHeader(selectedCount: Int, total: Int) {
        val titleX = panelX + padX
        ui.drawText(24, set.name, titleX, headCy, pal.ink, 24f * 0.01f)
        val titleW = ui.textWidth(24, set.name, 24f * 0.01f)

        val chipText = if (set.type == ItemType.BLOCK) "Blocks" else "Items"
        val chipW = ui.textWidth(12, chipText, 12f * 0.03f) + 18f
        val chipH = 22f
        val chipX = titleX + titleW + 12f
        ui.drawRoundedRect(chipX, headCy - chipH / 2f, chipW, chipH, 11f, pal.accentSoft)
        ui.drawTextCentered(12, chipText, chipX + chipW / 2f, headCy, pal.accentDeep, 12f * 0.03f)

        val p1 = Lang.tr("clickgui.item.selected_count")
        val p2 = selectedCount.toString()
        val p3 = " / $total"
        val w1 = ui.textWidth(13, p1)
        val w2 = ui.textWidth(13, p2)
        val w3 = ui.textWidth(13, p3)
        var sx = panelX + panelW - padX - (w1 + w2 + w3)
        ui.drawText(13, p1, sx, headCy, pal.muted, 13f * 0.02f)
        sx += w1
        ui.drawText(13, p2, sx, headCy, pal.accentDeep, 13f * 0.02f)
        sx += w2
        ui.drawText(13, p3, sx, headCy, pal.muted, 13f * 0.02f)
    }

    private fun drawSearchBox() {
        val x = searchRect.x
        val y = searchRect.y
        val w = searchRect.w
        val h = searchRect.h
        val cy = searchRect.cy

        if (searchFocused) {
            ui.drawRoundedRect(x - 3f, y - 3f, w + 6f, h + 6f, 15f, withAlpha(pal.accent, 0.12f))
            ui.drawRoundedRect(x, y, w, h, 12f, pal.accentSofter)
            ui.drawRoundedOutline(x, y, w, h, 12f, pal.accent, 1.5f)
        } else {
            ui.drawRoundedRect(x, y, w, h, 12f, pal.surface2)
            ui.drawRoundedOutline(x, y, w, h, 12f, pal.cardBorder, 1f)
        }

        ui.drawIcon(24, FlatIcons.SEARCH, x + 13f + 12f, cy, if (searchFocused) pal.accentDeep else pal.muted)

        val textX = x + 46f
        val maxW = w - 46f - 14f
        if (searchText.isEmpty()) {
            ui.drawText(15, Lang.tr("clickgui.item.search"), textX, cy, pal.muted)
            if (searchFocused && blink()) {
                ui.drawRect(textX, cy - 9f, 1.5f, 18f, pal.accent)
            }
            return
        }

        val caretIndex = buffer.caret.coerceIn(0, searchText.length)
        val caretW = ui.textWidth(15, searchText.substring(0, caretIndex))
        val totalW = ui.textWidth(15, searchText)
        if (caretW - searchScroll > maxW) searchScroll = caretW - maxW
        if (caretW < searchScroll) searchScroll = caretW
        searchScroll = searchScroll.coerceIn(0f, max(0f, totalW - maxW))

        ui.enableScissor(textX, y + 6f, maxW, h - 12f)
        try {
            ui.drawText(15, searchText, textX - searchScroll, cy, pal.ink)
            if (searchFocused && blink()) {
                ui.drawRect(textX - searchScroll + caretW + 1.5f, cy - 9f, 1.5f, 18f, pal.accent)
            }
        } finally {
            ui.disableScissor()
        }
    }

    private fun drawCountPill(count: Int, right: Float, cy: Float) {
        val text = count.toString()
        val w = ui.textWidth(11, text) + 16f
        val h = 17f
        val x = right - w
        ui.drawRoundedRect(x, cy - h / 2f, w, h, 8.5f, pal.card)
        ui.drawRoundedOutline(x, cy - h / 2f, w, h, 8.5f, pal.cardBorder, 1f)
        ui.drawTextCentered(11, text, x + w / 2f, cy, pal.muted)
    }

    private fun keyOf(stack: ItemStack): String {
        val damage = try {
            stack.itemDamage
        } catch (_: Throwable) {
            0
        }
        return (ItemSetting.idOf(stack) ?: "") + "#" + damage
    }

    private fun drawItemRow(stack: ItemStack, row: FlatRect, selected: Boolean, hovered: Boolean) {
        ui.drawRoundedRect(row.x, row.y, row.w, row.h, 13f, if (selected) pal.accentSofter else pal.card)
        ui.drawRoundedOutline(
            row.x, row.y, row.w, row.h, 13f,
            if (selected) pal.selectedBorder else pal.cardBorder, 1f
        )

        val tileSize = 34f
        val ix = row.x + 9f
        val iy = row.y + (row.h - tileSize) / 2f
        ui.drawRoundedRect(ix, iy, tileSize, tileSize, 9f, pal.blockTile)
        ui.drawItemIcon(stack, ix + 2f, iy + 2f, tileSize - 4f, tileSize - 4f)
        ui.drawRoundedOutline(ix, iy, tileSize, tileSize, 9f, pal.cardBorder, 1f)

        val textX = ix + tileSize + 11f
        val actionX = row.x + row.w - 9f - 28f
        val maxTextW = actionX - 8f - textX
        ui.drawText(15, ui.fitText(15, ItemSetting.displayName(stack), maxTextW), textX, row.y + 20f, pal.ink)
        val id = ItemSetting.idOf(stack) ?: "minecraft:unknown"
        ui.drawText(11, ui.fitText(11, id, maxTextW), textX, row.y + 37f, pal.muted2, 11f * 0.02f)

        val btnX = actionX
        val btnY = row.y + (row.h - 28f) / 2f
        val key = (if (selected) "s:" else "a:") + keyOf(stack)
        val anim = btnHover.getOrPut(key) { 0f }
        val next = screen.approach(anim, if (hovered) 1f else 0f, 18f)
        btnHover[key] = next

        if (!selected) {
            ui.drawRoundedRect(btnX, btnY, 28f, 28f, 9f, lerpColor(pal.accentSoft, pal.accent, next))
            ui.drawIcon(21, FlatIcons.ADD, btnX + 14f, btnY + 14f, lerpColor(pal.accentDeep, FlatTheme.WHITE, next))
        } else {
            if (next > 0.01f) {
                ui.drawRoundedRect(
                    btnX, btnY, 28f, 28f, 9f,
                    withAlpha(pal.surface2, (alphaOf(pal.surface2) / 255f) * next)
                )
            }
            ui.drawRoundedOutline(btnX, btnY, 28f, 28f, 9f, lerpColor(pal.cardBorder, pal.accent, next * 0.6f), 1f)
            ui.drawIcon(21, FlatIcons.REMOVE, btnX + 14f, btnY + 14f, lerpColor(pal.muted, pal.ink, next))
        }
    }

    private fun matches(stack: ItemStack, query: String): Boolean {
        val id = ItemSetting.idOf(stack) ?: ""
        if (id.lowercase(Locale.ROOT).contains(query)) return true
        return ItemSetting.displayName(stack).lowercase(Locale.ROOT).contains(query)
    }

    private fun blink(): Boolean = (screen.nowMs / 530L) % 2L == 0L

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (!panelRect.contains(mx, my)) {
            screen.closePopup()
            return true
        }
        if (button != 0) return true

        if (searchRect.contains(mx, my, 2f)) {
            searchFocused = true
            buffer.moveCaretToEnd()
            return true
        }
        searchFocused = false

        val listH = listBottom - listTop
        if (my >= listTop && my <= listBottom) {
            if (availMaxNow > 0.5f && availBarHit.contains(mx, my)) {
                if (availThumbHit.contains(mx, my)) {
                    availGrab = my - availThumbHit.y
                } else {
                    availGrab = availThumbHit.h / 2f
                    val usable = max(1f, listH - availThumbHit.h)
                    val ratio = ((my - availGrab - listTop) / usable).coerceIn(0f, 1f)
                    availTarget = ratio * availMaxNow
                    availScroll = availTarget
                }
                availDrag = true
                return true
            }
            if (selMaxNow > 0.5f && selBarHit.contains(mx, my)) {
                if (selThumbHit.contains(mx, my)) {
                    selGrab = my - selThumbHit.y
                } else {
                    selGrab = selThumbHit.h / 2f
                    val usable = max(1f, listH - selThumbHit.h)
                    val ratio = ((my - selGrab - listTop) / usable).coerceIn(0f, 1f)
                    selTarget = ratio * selMaxNow
                    selScroll = selTarget
                }
                selDrag = true
                return true
            }
        }

        if (my >= listTop && my <= listBottom) {
            if (mx >= col1X && mx <= col1X + colW) {
                for (hit in availHits) {
                    if (hit.rect.contains(mx, my)) {
                        set.add(hit.stack)
                        return true
                    }
                }
            } else if (mx >= col2X && mx <= col2X + colW) {
                for (hit in selHits) {
                    if (hit.rect.contains(mx, my)) {
                        set.remove(hit.stack)
                        return true
                    }
                }
            }
        }
        return true
    }

    override fun mouseReleased(button: Int) {
        availDrag = false
        selDrag = false
    }

    override fun mouseScrolled(mx: Float, my: Float, amount: Float): Boolean {
        if (!panelRect.contains(mx, my)) return false
        if (my < listTop || my > listBottom) return true
        val listH = listBottom - listTop
        if (mx >= col1X && mx <= col1X + colW) {
            val maxScroll = max(0f, availContentH - listH)
            availTarget = (availTarget - amount * (rowH + rowGap)).coerceIn(0f, maxScroll)
            return true
        }
        if (mx >= col2X && mx <= col2X + colW) {
            val maxScroll = max(0f, selContentH - listH)
            selTarget = (selTarget - amount * (rowH + rowGap)).coerceIn(0f, maxScroll)
            return true
        }
        return true
    }

    override fun keyTyped(typedChar: Char, keyCode: Int): Boolean {
        if (!searchFocused) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                screen.closePopup()
                return true
            }
            val printable = typedChar >= ' ' && typedChar != '\u007f' &&
                    !Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) && !Keyboard.isKeyDown(Keyboard.KEY_RCONTROL)
            if (!printable) return false
            searchFocused = true
            buffer.moveCaretToEnd()
        }
        return when (buffer.handleKey(typedChar, keyCode)) {
            FlatTextBuffer.Result.CONSUMED -> true
            FlatTextBuffer.Result.ESCAPE -> {
                screen.closePopup()
                true
            }
            FlatTextBuffer.Result.ENTER -> {
                searchFocused = false
                true
            }
            FlatTextBuffer.Result.NOT_HANDLED -> false
        }
    }
}
