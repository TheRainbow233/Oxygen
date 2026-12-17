package org.oxygen.gui.font

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureUtil
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import java.awt.Color
import java.awt.Font
import java.awt.FontMetrics
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.image.BufferedImage

internal class Glyph(
    val page: Int,
    val u0: Float,
    val v0: Float,
    val u1: Float,
    val v1: Float,
    val width: Float,
    val height: Float,
    val bearingX: Float,
    val bearingY: Float,
    val advance: Float
)

internal class GlyphAtlas(
    logicalFont: Font,
    deviceScale: Float,
    antiAlias: Boolean,
    @Suppress("UNUSED_PARAMETER") fractionalMetrics: Boolean
) {

    companion object {
        private const val PAGE_SIZE = 512

        private const val SIDE_PADDING = 4

        private const val VERTICAL_PADDING = 1

        private const val NOMINAL_RATIO = 0.5f
    }

    private val unit = 1f / deviceScale.coerceAtLeast(1f)

    private val font: Font = logicalFont.deriveFont(logicalFont.size2D * NOMINAL_RATIO * deviceScale)

    private class Page(val size: Int) {
        var glId: Int = -1

        val image: BufferedImage = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)

        private var penX: Int = 1
        private var penY: Int = 1
        private var rowHeight: Int = 0

        fun allocate(width: Int, height: Int): IntArray? {
            if (rowHeight in 1 until height) {
                penX = 1
                penY += rowHeight + 1
                rowHeight = 0
            }
            if (penX + width + 1 > size) {
                penX = 1
                penY += rowHeight + 1
                rowHeight = 0
            }
            if (penY + height + 1 > size) {
                return null
            }
            val x = penX
            val y = penY
            if (height > rowHeight) {
                rowHeight = height
            }
            penX += width + 1
            return intArrayOf(x, y)
        }
    }

    private class Slot(val page: Page, val x: Int, val y: Int)

    private val pages = ArrayList<Page>()
    private val cache = HashMap<Int, Glyph?>()
    private val metrics: FontMetrics
    private val rasterHints: MutableMap<RenderingHints.Key, Any>

    init {
        val probe = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics()
        try {
            probe.font = font
            metrics = probe.fontMetrics
        } finally {
            probe.dispose()
        }
        rasterHints = HashMap()
        rasterHints[RenderingHints.KEY_TEXT_ANTIALIASING] =
            if (antiAlias) RenderingHints.VALUE_TEXT_ANTIALIAS_ON else RenderingHints.VALUE_TEXT_ANTIALIAS_OFF
        rasterHints[RenderingHints.KEY_ANTIALIASING] =
            if (antiAlias) RenderingHints.VALUE_ANTIALIAS_ON else RenderingHints.VALUE_ANTIALIAS_OFF
        rasterHints[RenderingHints.KEY_FRACTIONALMETRICS] = RenderingHints.VALUE_FRACTIONALMETRICS_OFF
    }

    val ascent: Float get() = metrics.ascent * unit

    val lineHeight: Float get() = (metrics.height + 2) * unit

    fun glyph(codePoint: Int): Glyph? {
        if (cache.containsKey(codePoint)) {
            return cache[codePoint]
        }
        val glyph = rasterize(codePoint)
        cache[codePoint] = glyph
        return glyph
    }

    private fun rasterize(codePoint: Int): Glyph? {
        val text = String(Character.toChars(codePoint))
        if (text.isBlank()) {
            return Glyph(0, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, metrics.stringWidth(text) * unit)
        }

        val advance = metrics.stringWidth(text)
        val cellWidth = advance + SIDE_PADDING * 2
        val cellHeight = metrics.height + VERTICAL_PADDING * 2
        if (cellWidth <= 0 || cellHeight <= 0) {
            return Glyph(0, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, advance * unit)
        }

        val slot = allocateSlot(cellWidth, cellHeight) ?: return null
        val page = slot.page
        val x = slot.x
        val y = slot.y

        val graphics = page.image.createGraphics()
        try {
            graphics.addRenderingHints(rasterHints)
            graphics.font = font
            graphics.color = Color.WHITE
            graphics.drawString(text, x + SIDE_PADDING, y + VERTICAL_PADDING + metrics.ascent)
        } finally {
            graphics.dispose()
        }

        upload(page, x, y, cellWidth, cellHeight)

        val size = page.size.toFloat()
        return Glyph(
            page.glId,
            x / size,
            y / size,
            (x + cellWidth) / size,
            (y + cellHeight) / size,
            cellWidth * unit,
            cellHeight * unit,
            -SIDE_PADDING * unit,
            -(VERTICAL_PADDING + metrics.ascent) * unit,
            advance * unit
        )
    }

    private fun allocateSlot(width: Int, height: Int): Slot? {
        for (page in pages) {
            val position = page.allocate(width, height)
            if (position != null) {
                return Slot(page, position[0], position[1])
            }
        }
        val page = newPage() ?: return null
        val position = page.allocate(width, height) ?: return null
        return Slot(page, position[0], position[1])
    }

    private fun newPage(): Page? {
        val page = Page(PAGE_SIZE)
        page.glId = TextureUtil.uploadTextureImageAllocate(TextureUtil.glGenTextures(), page.image, false, true)
        if (page.glId <= 0) {
            return null
        }
        pages.add(page)
        return page
    }

    private fun upload(page: Page, x: Int, y: Int, width: Int, height: Int) {
        if (page.glId <= 0) {
            return
        }
        val pixels = IntArray(width * height)
        page.image.getRGB(x, y, width, height, pixels, 0, width)

        val buffer = BufferUtils.createByteBuffer(width * height * 4)
        for (pixel in pixels) {
            buffer.put((pixel shr 16 and 0xFF).toByte())
            buffer.put((pixel shr 8 and 0xFF).toByte())
            buffer.put((pixel and 0xFF).toByte())
            buffer.put((pixel ushr 24 and 0xFF).toByte())
        }
        buffer.flip()

        GlStateManager.bindTexture(page.glId)
        GL11.glTexSubImage2D(
            GL11.GL_TEXTURE_2D, 0, x, y, width, height,
            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer
        )
    }

    fun dispose() {
        for (page in pages) {
            if (page.glId > 0) {
                TextureUtil.deleteTexture(page.glId)
            }
        }
        pages.clear()
        cache.clear()
    }
}
