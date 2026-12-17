package org.oxygen.gui.clickgui.flat

import org.oxygen.utils.Lang
import org.oxygen.module.setting.TextSetting
import kotlin.math.abs
import kotlin.math.max

internal class FlatTextCard(screen: FlatClickGui, private val set: TextSetting) :
    FlatSettingCard(screen, set), FlatTextEditor {

    private var focused = false
    private var textScroll = 0f
    private var inputRect = FlatRect(0f, 0f, 0f, 0f)

    private val buffer = FlatTextBuffer(set.maxLength, { set.value }, { set.value = it })

    override fun height(): Float = 97f

    override fun draw(mx: Float, my: Float) {
        drawCard()
        val headerCy = y + 24f

        ui.drawText(16, ui.fitText(16, set.name, width - 32f - 96f), x + 16f, headerCy, pal.ink)
        val count = "${set.value.length} / ${set.maxLength}"
        ui.drawTextRight(12, count, x + width - 16f, headerCy, if (focused) pal.accentDeep else pal.muted2)

        val ix = x + 16f
        val iy = y + 45f
        val iw = width - 32f
        val ih = 38f
        inputRect = FlatRect(ix, iy, iw, ih)
        val centerY = iy + ih / 2f

        if (focused) {
            ui.drawRoundedRect(ix - 3f, iy - 3f, iw + 6f, ih + 6f, 14f, withAlpha(pal.accent, 0.13f))
            ui.drawRoundedRect(ix, iy, iw, ih, 11f, pal.accentSofter)
            ui.drawRoundedOutline(ix, iy, iw, ih, 11f, pal.accent, 1.5f)
        } else {
            ui.drawRoundedRect(ix, iy, iw, ih, 11f, pal.surface2)
            ui.drawRoundedOutline(ix, iy, iw, ih, 11f, pal.cardBorder, 1f)
        }

        val text = set.value
        val textX = ix + 13f
        val maxW = iw - 26f

        if (text.isEmpty()) {
            if (!focused) {
                ui.drawText(15, Lang.tr("clickgui.text.placeholder"), textX, centerY, pal.muted2)
            } else if (blink()) {
                ui.drawRect(textX, centerY - 9f, 1.5f, 18f, pal.accent)
            }
            return
        }

        val caretIndex = buffer.caret.coerceIn(0, text.length)
        val caretW = ui.textWidth(15, text.substring(0, caretIndex))
        val totalW = ui.textWidth(15, text)
        if (caretW - textScroll > maxW) textScroll = caretW - maxW
        if (caretW < textScroll) textScroll = caretW
        textScroll = textScroll.coerceIn(0f, max(0f, totalW - maxW))

        ui.enableScissor(ix + 2f, iy + 2f, iw - 4f, ih - 4f)
        try {
            ui.drawText(15, text, textX - textScroll, centerY, pal.ink)
            if (focused && blink()) {
                ui.drawRect(textX - textScroll + caretW + 1.5f, centerY - 9f, 1.5f, 18f, pal.accent)
            }
        } finally {
            ui.disableScissor()
        }
    }

    override fun containsVirtual(mx: Float, my: Float): Boolean = inputRect.contains(mx, my, 2f)

    override fun onKeyTyped(typedChar: Char, keyCode: Int): Boolean {
        if (!focused) return false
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
        focused = false
    }

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return false
        if (inputRect.contains(mx, my, 2f)) {
            screen.focusText(this)
            focused = true
            moveCaretTo(mx)
            return true
        }
        return isHovered(mx, my)
    }

    private fun moveCaretTo(mx: Float) {
        val text = set.value
        if (text.isEmpty()) {
            buffer.setCaret(0)
            return
        }
        val target = mx - inputRect.x - 13f + textScroll
        var best = 0
        var bestDist = abs(target)
        for (i in 1..text.length) {
            val w = ui.textWidth(15, text.substring(0, i))
            val d = abs(w - target)
            if (d <= bestDist) {
                best = i
                bestDist = d
            }
        }
        buffer.setCaret(best)
    }

    private fun blink(): Boolean = (screen.nowMs / 530L) % 2L == 0L
}
