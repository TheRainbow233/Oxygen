package org.oxygen.gui.font

import java.awt.Font
import kotlin.math.roundToInt

open class OxygenFont(
    @JvmField var font: Font,
    val antiAlias: Boolean,
    val fractionalMetrics: Boolean
) {

    private var deviceScale: Float = 1f

    private var atlas: GlyphAtlas = GlyphAtlas(font, deviceScale, antiAlias, fractionalMetrics)

    internal val ascent: Float get() = atlas.ascent

    internal val lineHeight: Float get() = atlas.lineHeight

    open fun getHeight(): Int = lineHeight.roundToInt()

    internal fun glyph(codePoint: Int): Glyph? = atlas.glyph(codePoint)

    internal fun ensureDeviceScale(scale: Float) {
        val normalized = scale.coerceAtLeast(1f)
        if (normalized == deviceScale) {
            return
        }
        deviceScale = normalized
        atlas.dispose()
        atlas = GlyphAtlas(font, deviceScale, antiAlias, fractionalMetrics)
    }

    fun setFont(newFont: Font) {
        if (newFont === font) {
            return
        }
        font = newFont
        atlas.dispose()
        atlas = GlyphAtlas(newFont, deviceScale, antiAlias, fractionalMetrics)
    }
}
