package org.oxygen.gui.clickgui.flat

import org.oxygen.utils.Lang
import org.oxygen.module.setting.ColorSetting
import org.lwjgl.input.Keyboard
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.roundToInt

internal class FlatColorPopup(
    private val screen: FlatClickGui,
    private val set: ColorSetting
) : FlatPopup {

    private val ui get() = screen.ui
    private val pal get() = screen.palette

    private val alphaEnabled = set.allowAlpha

    private enum class DragMode { NONE, SB, HUE, ALPHA }

    private val panelW = 636f
    private val panelH = 356f
    private val panelX = (FlatMetrics.STAGE_W - panelW) / 2f
    private val panelY = (FlatMetrics.STAGE_H - panelH) / 2f
    private val panelRect = FlatRect(panelX, panelY, panelW, panelH)

    private val headCy = panelY + 38f
    private val sbSize = 260f
    private val sbX = panelX + 26f
    private val sbY = panelY + 74f
    private val ctrlX = sbX + sbSize + 24f
    private val ctrlW = panelX + panelW - 26f - ctrlX

    private val previewY = sbY
    private val hueBlockTop = sbY + 72f + 16f
    private val hueHeadCy = hueBlockTop + 8f
    private val hueTrackY = hueBlockTop + 24f
    private val alphaBlockTop = hueTrackY + 14f + 16f
    private val alphaHeadCy = alphaBlockTop + 8f
    private val alphaTrackY = alphaBlockTop + 24f
    private val rgbaY = if (alphaEnabled) alphaTrackY + 14f + 18f else hueTrackY + 14f + 18f

    private var hue = 0f
    private var sat = 0f
    private var bri = 0f
    private var alpha = 255
    private var drag = DragMode.NONE

    init {
        val hsb = Color.RGBtoHSB(set.red, set.green, set.blue, null)
        hue = hsb[0]
        sat = hsb[1]
        bri = hsb[2]
        alpha = if (alphaEnabled) set.alpha else 255
    }

    private fun currentRgb(): Int = Color.HSBtoRGB(hue, sat, bri) and 0xFFFFFF

    private fun applyColor() {
        val rgb = currentRgb()
        val a = if (alphaEnabled) alpha.coerceIn(0, 255) else 255
        set.value = (a shl 24) or rgb
    }

    override fun draw(mx: Float, my: Float) {
        applyDrag(mx, my)

        val pal = pal
        ui.drawSoftShadow(panelX, panelY, panelW, panelH, 26f, pal.windowShadowRgb, 0.36f, 16f, 6f, 8)
        ui.drawRoundedRect(panelX, panelY, panelW, panelH, 26f, pal.window)
        ui.drawRoundedOutline(panelX, panelY, panelW, panelH, 26f, pal.windowBorder, 1f)
        ui.drawRoundedOutline(panelX + 1f, panelY + 1f, panelW - 2f, panelH - 2f, 25f, pal.cardBorder, 0.8f)

        val rgb = currentRgb()
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        val alphaPercent = (alpha / 255f * 100f).roundToInt()

        drawHeader(alphaPercent)
        drawSbArea()
        drawPreview(rgb, r, g, b, alphaPercent)
        drawHueSlider()
        if (alphaEnabled) drawAlphaSlider(rgb)
        drawRgbaRow(r, g, b)
    }

    private fun drawHeader(alphaPercent: Int) {
        val pal = pal
        val titleX = panelX + 26f
        ui.drawText(24, set.name, titleX, headCy, pal.ink, 24f * 0.01f)
        val titleW = ui.textWidth(24, set.name, 24f * 0.01f)

        val chipText = "ColorSetting"
        val chipW = ui.textWidth(12, chipText, 12f * 0.03f) + 18f
        val chipH = 22f
        val chipX = titleX + titleW + 12f
        ui.drawRoundedRect(chipX, headCy - chipH / 2f, chipW, chipH, 11f, pal.accentSoft)
        ui.drawTextCentered(12, chipText, chipX + chipW / 2f, headCy, pal.accentDeep, 12f * 0.03f)

        val summary = if (alphaEnabled) Lang.tr("clickgui.color.rgba", alphaPercent) else Lang.tr("clickgui.color.rgb")
        ui.drawTextRight(13, summary, panelX + panelW - 26f, headCy, pal.muted, 13f * 0.02f)
    }

    private fun drawSbArea() {
        ui.drawRoundedHsvSquare(sbX, sbY, sbSize, sbSize, 18f, hue)

        val mx = sbX + sat * sbSize
        val my = sbY + (1f - bri) * sbSize
        ui.drawCircle(mx, my + 1.4f, 11.6f, withAlphaInt(0x000000, 0x50))
        ui.drawCircleOutline(mx, my, 10f, FlatTheme.WHITE, 2.5f)
    }

    private fun drawPreview(rgb: Int, r: Int, g: Int, b: Int, alphaPercent: Int) {
        val pal = pal
        ui.drawRoundedRect(ctrlX, previewY, ctrlW, 72f, 16f, pal.card)
        ui.drawRoundedOutline(ctrlX, previewY, ctrlW, 72f, 16f, pal.cardBorder, 1f)

        val sw = 50f
        val swX = ctrlX + 14f
        val swY = previewY + 11f
        ui.drawRoundedRect(swX, swY + 2f, sw, sw, 13f, withAlpha(0x506EE8, 0.26f))
        ui.drawRoundedRect(swX, swY, sw, sw, 13f, (0xFF shl 24) or rgb)
        ui.drawRoundedOutline(swX, swY, sw, sw, 13f, FlatTheme.WHITE, 2f)

        val textX = swX + sw + 14f
        ui.drawText(21, hexColor(rgb), textX, previewY + 28f, pal.ink, 21f * 0.04f)
        ui.drawText(12, "RGB $r · $g · $b  /  Alpha $alphaPercent%", textX, previewY + 51f, pal.muted, 12f * 0.02f)
    }

    private val hueStops = intArrayOf(
        0xFFFF0000.toInt(), 0xFFFFFF00.toInt(), 0xFF00FF00.toInt(), 0xFF00FFFF.toInt(),
        0xFF0000FF.toInt(), 0xFFFF00FF.toInt(), 0xFFFF0000.toInt()
    )

    private fun drawHueSlider() {
        val pal = pal
        ui.drawText(13, "Hue", ctrlX, hueHeadCy, pal.ink2)
        ui.drawTextRight(12, "${(hue * 360f).roundToInt()}°", ctrlX + ctrlW, hueHeadCy, pal.muted, 12f * 0.03f)
        ui.drawRoundedHorizontalGradient(ctrlX, hueTrackY, ctrlW, 14f, 7f, hueStops)
        drawSliderThumb(ctrlX + hue * ctrlW, hueTrackY + 7f)
    }

    private fun drawAlphaSlider(rgb: Int) {
        val pal = pal
        ui.drawText(13, "Alpha", ctrlX, alphaHeadCy, pal.ink2)
        ui.drawTextRight(
            12, "${(alpha / 255f * 100f).roundToInt()}%",
            ctrlX + ctrlW, alphaHeadCy, pal.muted, 12f * 0.03f
        )
        ui.drawRoundedRect(ctrlX, alphaTrackY, ctrlW, 14f, 7f, 0xFFDBE3F3.toInt())
        val cell = 7f
        ui.enableScissor(ctrlX, alphaTrackY, ctrlW, 14f)
        try {
            val cols = ceil(ctrlW / cell).toInt()
            for (col in 0 until cols) {
                for (row in 0 until 2) {
                    if ((row + col) % 2 == 0) {
                        ui.drawRect(ctrlX + col * cell, alphaTrackY + row * cell, cell, cell, 0xFFFFFFFF.toInt())
                    }
                }
            }
        } finally {
            ui.disableScissor()
        }
        ui.coverRoundedCorners(ctrlX, alphaTrackY, ctrlW, 14f, 7f, pal.window)
        ui.drawRoundedHorizontalGradient(
            ctrlX, alphaTrackY, ctrlW, 14f, 7f,
            intArrayOf(withAlphaInt(rgb, 0), withAlphaInt(rgb, 255))
        )
        drawSliderThumb(ctrlX + (alpha / 255f) * ctrlW, alphaTrackY + 7f)
    }

    private fun drawSliderThumb(tx: Float, cy: Float) {
        ui.drawCircle(tx, cy + 1.5f, 11.4f, withAlpha(pal.cardShadowRgb, 0.28f))
        ui.drawCircle(tx, cy, 10f, FlatTheme.WHITE)
        ui.drawCircleOutline(tx, cy, 10f, pal.accent, 2f)
    }

    private fun drawRgbaRow(r: Int, g: Int, b: Int) {
        val pal = pal
        val values: IntArray
        val labels: Array<String>
        val colors: IntArray
        if (alphaEnabled) {
            values = intArrayOf(r, g, b, alpha)
            labels = arrayOf("R", "G", "B", "A")
            colors = intArrayOf(0xFFE56B6B.toInt(), 0xFF58B878.toInt(), 0xFF5A8FEA.toInt(), pal.accentDeep)
        } else {
            values = intArrayOf(r, g, b)
            labels = arrayOf("R", "G", "B")
            colors = intArrayOf(0xFFE56B6B.toInt(), 0xFF58B878.toInt(), 0xFF5A8FEA.toInt())
        }
        val gap = 10f
        val n = values.size
        val boxW = (ctrlW - gap * (n - 1)) / n
        val boxH = 46f
        for (i in 0 until n) {
            val bx = ctrlX + i * (boxW + gap)
            ui.drawRoundedRect(bx, rgbaY, boxW, boxH, 11f, pal.surface2)
            ui.drawRoundedOutline(bx, rgbaY, boxW, boxH, 11f, pal.cardBorder, 1f)
            ui.drawText(10, labels[i], bx + 10f, rgbaY + 14f, colors[i], 10f * 0.12f)
            ui.drawText(15, values[i].toString(), bx + 10f, rgbaY + 31f, pal.ink, 15f * 0.02f)
        }
    }

    private fun applyDrag(mx: Float, my: Float) {
        when (drag) {
            DragMode.SB -> {
                sat = ((mx - sbX) / sbSize).coerceIn(0f, 1f)
                bri = (1f - (my - sbY) / sbSize).coerceIn(0f, 1f)
                applyColor()
            }
            DragMode.HUE -> {
                hue = ((mx - ctrlX) / ctrlW).coerceIn(0f, 0.9995f)
                applyColor()
            }
            DragMode.ALPHA -> {
                alpha = (((mx - ctrlX) / ctrlW).coerceIn(0f, 1f) * 255f).roundToInt()
                applyColor()
            }
            DragMode.NONE -> {
            }
        }
    }

    private fun onTrack(mx: Float, my: Float, trackY: Float): Boolean =
        mx >= ctrlX - 10f && mx <= ctrlX + ctrlW + 10f &&
                my >= trackY - 8f && my <= trackY + 22f

    override fun mouseClicked(mx: Float, my: Float, button: Int): Boolean {
        if (!panelRect.contains(mx, my)) {
            screen.closePopup()
            return true
        }
        if (button != 0) return true
        if (mx >= sbX && mx <= sbX + sbSize && my >= sbY && my <= sbY + sbSize) {
            drag = DragMode.SB
            applyDrag(mx, my)
            return true
        }
        if (onTrack(mx, my, hueTrackY)) {
            drag = DragMode.HUE
            applyDrag(mx, my)
            return true
        }
        if (alphaEnabled && onTrack(mx, my, alphaTrackY)) {
            drag = DragMode.ALPHA
            applyDrag(mx, my)
            return true
        }
        return true
    }

    override fun mouseReleased(button: Int) {
        drag = DragMode.NONE
    }

    override fun keyTyped(typedChar: Char, keyCode: Int): Boolean {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            screen.closePopup()
            return true
        }
        return false
    }
}
