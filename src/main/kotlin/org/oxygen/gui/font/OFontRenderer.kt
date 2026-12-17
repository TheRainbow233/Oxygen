package org.oxygen.gui.font

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11
import java.awt.Font
import kotlin.math.roundToInt

class OFontRenderer(
    font: Font,
    antiAlias: Boolean = true,
    fractionalMetrics: Boolean = true,
    private val keepPrivateUse: Boolean = false
) : OxygenFont(font, antiAlias, fractionalMetrics) {

    private class Decoration(
        val x0: Float,
        val x1: Float,
        val y: Float,
        val thickness: Float,
        val color: Int
    )

    companion object {
        private const val COLOR_CODE_CHARS = "0123456789abcdefklmnor"
        private const val MAX_WIDTH_CACHE = 4096

        private val SYMBOL_REPLACEMENTS: Map<Char, Char> = mapOf(
            '▬' to '=', '❤' to '♥', '⋆' to '☆', '☠' to '☆', '✰' to '☆', '✫' to '☆',
            '✙' to '+', '⬅' to '←', '⬆' to '↑', '⬇' to '↓', '➡' to '→',
            '⬈' to '↗', '⬋' to '↙', '⬉' to '↖', '⬊' to '↘', '✦' to '♦'
        )
    }

    private val colorCode = IntArray(32)
    private val widthCache = HashMap<String, Int>()

    private var cachedDisplayWidth = -1
    private var cachedDisplayHeight = -1
    private var cachedGuiScale = -1
    private var cachedDeviceScale = 1f

    init {
        setupMinecraftColorCodes()
    }

    fun drawStringWithShadow(text: String, x: Float, y: Float, color: Int): Float =
        drawStringWithShadow(text, x.toDouble(), y.toDouble(), color)

    fun drawStringWithShadow(text: String, x: Double, y: Double, color: Int): Float {
        val shadowEnd = drawString(text, x + 0.5, y + 0.5, color, true)
        val textEnd = drawString(text, x, y, color, false)
        return maxOf(shadowEnd, textEnd)
    }

    fun drawString(text: String, x: Float, y: Float, color: Int): Float =
        drawString(text, x.toDouble(), y.toDouble(), color, false)

    fun drawCenteredString(text: String, x: Float, y: Float, color: Int): Float =
        drawString(text, x - getStringWidth(text) / 2, y, color)

    fun drawString(text: String, x: Double, y: Double, color: Int, shadow: Boolean): Float {
        val prepared = sanitize(text)
        if (prepared.isEmpty()) {
            return 0f
        }
        val argb = adjustColor(color, shadow)
        return render(prepared, x - 1.0, y, argb, shadow)
    }

    fun getStringWidth(text: String?): Int {
        if (text.isNullOrEmpty()) {
            return 0
        }
        widthCache[text]?.let { return it }

        ensureDeviceScale(currentDeviceScale())

        val prepared = sanitize(text)
        var width = 0f
        var index = 0
        while (index < prepared.length) {
            val character = prepared[index]
            if (character == '\u00a7' && index + 1 < prepared.length) {
                index += 2
                continue
            }
            val codePoint = codePointAt(prepared, index)
            glyph(codePoint)?.let { width += it.advance }
            index += Character.charCount(codePoint)
        }

        val result = width.roundToInt().coerceAtLeast(0)
        if (widthCache.size >= MAX_WIDTH_CACHE) {
            widthCache.clear()
        }
        widthCache[text] = result
        return result
    }

    private fun render(text: String, startX: Double, startY: Double, argb: Int, shadow: Boolean): Float {
        ensureDeviceScale(currentDeviceScale())

        val baseline = startY.toFloat() + ascent
        var penX = startX.toFloat()

        var currentColor = argb
        var underline = false
        var strikeThrough = false

        val tessellator = Tessellator.getInstance()
        val world: WorldRenderer = tessellator.worldRenderer
        val decorations = ArrayList<Decoration>(0)

        var drawing = false
        var currentPage = -1

        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.enableTexture2D()

        fun flush() {
            if (drawing) {
                tessellator.draw()
                drawing = false
            }
        }

        fun beginBatch(page: Int) {
            if (drawing) {
                if (page == currentPage) {
                    return
                }
                flush()
            }
            GlStateManager.bindTexture(page)
            applyColor(currentColor)
            world.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
            drawing = true
            currentPage = page
        }

        fun switchColor(color: Int) {
            flush()
            currentColor = color
        }

        try {
            var index = 0
            while (index < text.length) {
                val character = text[index]

                if (character == '\u00a7' && index + 1 < text.length) {
                    var colorIndex = COLOR_CODE_CHARS.indexOf(text[index + 1].lowercaseChar())
                    if (colorIndex < 16) {
                        underline = false
                        strikeThrough = false
                        if (colorIndex < 0) {
                            colorIndex = 15
                        }
                        var tableIndex = colorIndex
                        if (shadow) {
                            tableIndex += 16
                        }
                        switchColor((argb and -0x1000000) or colorCode[tableIndex])
                    } else if (colorIndex == 18) {
                        strikeThrough = true
                    } else if (colorIndex == 19) {
                        underline = true
                    } else if (colorIndex == 21) {
                        underline = false
                        strikeThrough = false
                        switchColor(argb)
                    }
                    index += 2
                    continue
                }

                val codePoint = codePointAt(text, index)
                val glyph = glyph(codePoint)
                if (glyph != null) {
                    if (glyph.width > 0f && glyph.height > 0f) {
                        beginBatch(glyph.page)
                        val scale = cachedDeviceScale
                        val leftDevice = ((penX + glyph.bearingX) * scale).roundToInt().toFloat()
                        val topDevice = ((baseline + glyph.bearingY) * scale).roundToInt().toFloat()
                        val widthDevice = (glyph.width * scale).roundToInt().toFloat()
                        val heightDevice = (glyph.height * scale).roundToInt().toFloat()
                        val left = leftDevice / scale
                        val top = topDevice / scale
                        val right = (leftDevice + widthDevice) / scale
                        val bottom = (topDevice + heightDevice) / scale
                        world.pos(left.toDouble(), top.toDouble(), 0.0)
                            .tex(glyph.u0.toDouble(), glyph.v0.toDouble()).endVertex()
                        world.pos(left.toDouble(), bottom.toDouble(), 0.0)
                            .tex(glyph.u0.toDouble(), glyph.v1.toDouble()).endVertex()
                        world.pos(right.toDouble(), bottom.toDouble(), 0.0)
                            .tex(glyph.u1.toDouble(), glyph.v1.toDouble()).endVertex()
                        world.pos(right.toDouble(), top.toDouble(), 0.0)
                            .tex(glyph.u1.toDouble(), glyph.v0.toDouble()).endVertex()
                    }
                    if (strikeThrough) {
                        decorations.add(
                            Decoration(penX, penX + glyph.advance, baseline - ascent * 0.4f, 0.67f, currentColor)
                        )
                    }
                    if (underline) {
                        decorations.add(
                            Decoration(penX, penX + glyph.advance, baseline + 1.5f, 0.67f, currentColor)
                        )
                    }
                    penX += glyph.advance
                }
                index += Character.charCount(codePoint)
            }

            flush()
            drawDecorations(decorations)
        } finally {
            try {
                flush()
            } catch (_: Throwable) {
            }
        }

        return penX
    }

    private fun drawDecorations(decorations: List<Decoration>) {
        if (decorations.isEmpty()) {
            return
        }
        GlStateManager.disableTexture2D()
        try {
            for (decoration in decorations) {
                applyColor(decoration.color)
                GL11.glBegin(GL11.GL_QUADS)
                GL11.glVertex2f(decoration.x0, decoration.y)
                GL11.glVertex2f(decoration.x1, decoration.y)
                GL11.glVertex2f(decoration.x1, decoration.y + decoration.thickness)
                GL11.glVertex2f(decoration.x0, decoration.y + decoration.thickness)
                GL11.glEnd()
            }
        } finally {
            GlStateManager.enableTexture2D()
        }
    }

    private fun currentDeviceScale(): Float {
        val mc = Minecraft.getMinecraft()
        val displayWidth = mc.displayWidth
        val displayHeight = mc.displayHeight
        val guiScale = mc.gameSettings.guiScale
        if (displayWidth != cachedDisplayWidth
            || displayHeight != cachedDisplayHeight
            || guiScale != cachedGuiScale
        ) {
            cachedDisplayWidth = displayWidth
            cachedDisplayHeight = displayHeight
            cachedGuiScale = guiScale
            cachedDeviceScale = ScaledResolution(mc).scaleFactor.toFloat()

        }
        return cachedDeviceScale
    }

    private fun applyColor(argb: Int) {
        GlStateManager.color(
            (argb shr 16 and 0xFF) / 255f,
            (argb shr 8 and 0xFF) / 255f,
            (argb and 0xFF) / 255f,
            (argb ushr 24 and 0xFF) / 255f
        )
    }

    private fun adjustColor(color: Int, shadow: Boolean): Int {
        var value = if (color == 553648127) 16777215 else color
        if (value and -67108864 == 0) {
            value = value or -0x1000000
        }
        if (shadow) {
            value = ((value and 16579836) shr 2) or (value and -0x1000000)
        }
        return value
    }

    private fun codePointAt(text: String, index: Int): Int {
        val character = text[index]
        if (Character.isHighSurrogate(character) && index + 1 < text.length) {
            val low = text[index + 1]
            if (Character.isLowSurrogate(low)) {
                return Character.toCodePoint(character, low)
            }
        }
        return character.code
    }

    private fun sanitize(text: String): String {
        if (keepPrivateUse) {
            return text
        }
        var needsWork = false
        for (character in text) {
            val code = character.code
            if (code in 50000..60000 || code == 9917 || SYMBOL_REPLACEMENTS.containsKey(character)) {
                needsWork = true
                break
            }
        }
        if (!needsWork) {
            return text
        }
        val builder = StringBuilder(text.length)
        for (character in text) {
            val code = character.code
            if (code in 50000..60000 || code == 9917) {
                continue
            }
            builder.append(SYMBOL_REPLACEMENTS[character] ?: character)
        }
        return builder.toString()
    }

    private fun setupMinecraftColorCodes() {
        for (index in 0 until 32) {
            val noClue = (index shr 3 and 1) * 85
            var red = (index shr 2 and 1) * 170 + noClue
            var green = (index shr 1 and 1) * 170 + noClue
            var blue = (index shr 0 and 1) * 170 + noClue
            if (index == 6) {
                red += 85
            }
            if (index >= 16) {
                red /= 4
                green /= 4
                blue /= 4
            }
            colorCode[index] = (red and 0xFF) shl 16 or ((green and 0xFF) shl 8) or (blue and 0xFF)
        }
    }
}
