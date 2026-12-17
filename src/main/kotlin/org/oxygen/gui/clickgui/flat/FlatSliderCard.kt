package org.oxygen.gui.clickgui.flat

import org.oxygen.module.setting.NumberValue
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.max

internal class FlatSliderCard(screen: FlatClickGui, private val set: NumberValue) :
    FlatSettingCard(screen, set) {

    private var dragging = false
    private var animatedPercent = percentOf(set)
    private var hover = 0f

    private var trackX = 0f
    private var trackW = 0f
    private var trackCy = 0f

    override fun height(): Float = 66f

    override fun draw(mx: Float, my: Float) {
        drawCard()
        val cy = y + 24f

        val label = ui.fitText(16, set.name, width - 32f - 80f)
        ui.drawText(16, label, x + 16f, cy, pal.ink)

        val valueText = format(set, set.value)
        val chipW = ui.textWidth(14, valueText, 14f * 0.02f) + 18f
        val chipH = 22f
        val chipX = x + width - 16f - chipW
        ui.drawRoundedRect(chipX, cy - chipH / 2f, chipW, chipH, 8f, pal.accentSoft)
        ui.drawTextCentered(14, valueText, chipX + chipW / 2f, cy, pal.accentDeep, 14f * 0.02f)

        trackX = x + 16f
        trackW = width - 32f
        trackCy = y + 49f

        val targetPercent = percentOf(set).coerceIn(0f, 1f)
        animatedPercent = screen.approach(animatedPercent, targetPercent, if (dragging) 26f else 12f)
        val percent = animatedPercent.coerceIn(0f, 1f)

        val hovered = mx >= trackX - 6f && mx <= trackX + trackW + 6f &&
                my >= trackCy - 14f && my <= trackCy + 14f
        hover = screen.approach(hover, if (hovered || dragging) 1f else 0f, 16f)

        ui.drawRoundedRect(trackX, trackCy - 3f, trackW, 6f, 3f, pal.track)
        val fillW = trackW * percent
        if (fillW > 0.01f) {
            ui.drawRoundedRect(trackX, trackCy - 3f, fillW, 6f, 3f, pal.accent)
        }

        val knobX = trackX + fillW
        val radius = 7f + 0.8f * hover
        ui.drawCircle(knobX, trackCy + 1.4f, radius + 1.6f, withAlpha(0x506EE8, 0.28f))
        ui.drawCircle(knobX, trackCy, radius, FlatTheme.WHITE)
        ui.drawCircleOutline(knobX, trackCy, radius, pal.accent, 2f)
    }

    override fun updateDrag(mx: Float, my: Float) {
        if (!dragging || trackW <= 0f) return
        set.value = valueAt(mx)
    }

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return false
        if (mx >= trackX - 6f && mx <= trackX + trackW + 6f &&
            my >= trackCy - 13f && my <= trackCy + 13f
        ) {
            dragging = true
            set.value = valueAt(mx)
            return true
        }
        return false
    }

    override fun mouseReleased(button: Int) {
        dragging = false
    }

    private fun valueAt(mx: Float): Double {
        val percent = ((mx - trackX) / trackW).coerceIn(0f, 1f)
        return snap(set, set.minValue + percent * (set.maxValue - set.minValue))
    }

    companion object {
        fun percentOf(set: NumberValue): Float {
            val range = set.maxValue - set.minValue
            if (range <= 0.0) return 0f
            return ((set.value - set.minValue) / range).coerceIn(0.0, 1.0).toFloat()
        }

        fun snap(set: NumberValue, value: Double): Double {
            val min = set.minValue
            val max = set.maxValue
            val step = set.step
            val clamped = value.coerceIn(min, max)
            if (step <= 0.0) return clamped
            val k = BigDecimal.valueOf(clamped)
                .divide(BigDecimal.valueOf(step), 0, java.math.RoundingMode.HALF_UP)
                .toLong()
            val snapped = BigDecimal.valueOf(step).multiply(BigDecimal.valueOf(k)).toDouble()
            return snapped.coerceIn(min, max)
        }

        fun format(set: NumberValue, value: Double): String {
            val stepScale = max(0, BigDecimal.valueOf(set.step).stripTrailingZeros().scale())
            val valueScale = max(0, BigDecimal.valueOf(value).stripTrailingZeros().scale())
            val scale = max(stepScale, valueScale)
            return String.format(Locale.ROOT, "%." + scale + "f", value)
        }
    }
}
