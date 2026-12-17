package org.oxygen.gui.clickgui.flat

import org.oxygen.Oxygen
import org.oxygen.gui.font.OFontRenderer
import org.oxygen.utils.render.RenderUtil
import net.minecraft.block.Block
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.client.renderer.texture.TextureMap
import net.minecraft.item.ItemBlock
import net.minecraft.item.ItemStack
import org.lwjgl.opengl.GL11
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

const val UI_BASE_W = 1920f
const val UI_BASE_H = 1080f

fun alphaOf(color: Int): Int = (color ushr 24) and 0xFF

fun withAlpha(color: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return (color and 0xFFFFFF) or (a shl 24)
}

fun withAlphaInt(color: Int, alpha: Int): Int {
    val a = alpha.coerceIn(0, 255)
    return (color and 0xFFFFFF) or (a shl 24)
}

fun scaleAlpha(color: Int, factor: Float): Int {
    val a = (((color ushr 24) and 0xFF) * factor.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
    return (color and 0xFFFFFF) or (a shl 24)
}

fun lerpColor(from: Int, to: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    return (lerpChannel((from ushr 24) and 0xFF, (to ushr 24) and 0xFF, k) shl 24) or
            (lerpChannel((from shr 16) and 0xFF, (to shr 16) and 0xFF, k) shl 16) or
            (lerpChannel((from shr 8) and 0xFF, (to shr 8) and 0xFF, k) shl 8) or
            lerpChannel(from and 0xFF, to and 0xFF, k)
}

fun lerpRgb(from: Int, to: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    return (lerpChannel((from shr 16) and 0xFF, (to shr 16) and 0xFF, k) shl 16) or
            (lerpChannel((from shr 8) and 0xFF, (to shr 8) and 0xFF, k) shl 8) or
            lerpChannel(from and 0xFF, to and 0xFF, k)
}

private fun lerpChannel(from: Int, to: Int, t: Float): Int =
    (from + (to - from) * t).roundToInt().coerceIn(0, 255)

class FlatUi {

    private val mc = Minecraft.getMinecraft()

    var scale = 1f
        private set
    var originX = 0f
        private set
    var originY = 0f
        private set

    var varPxPerUnit = 1f
        private set

    private val textFontCache = HashMap<Int, OFontRenderer>()
    private val iconFontCache = HashMap<Int, OFontRenderer>()
    private var fontRevision = -1
    private val blockSpriteCache = HashMap<Block, TextureAtlasSprite?>()
    private val arcCache = HashMap<Int, FloatArray>()
    private val circleCache = HashMap<Int, FloatArray>()

    fun update(sr: ScaledResolution) {
        scale = min(sr.scaledWidth / UI_BASE_W, sr.scaledHeight / UI_BASE_H)
        originX = (sr.scaledWidth - UI_BASE_W * scale) / 2f
        originY = (sr.scaledHeight - UI_BASE_H * scale) / 2f
        varPxPerUnit = scale * sr.scaleFactor
    }

    fun toVirtualX(nativeLogicalX: Float): Float = (nativeLogicalX - originX) / scale
    fun toVirtualY(nativeLogicalY: Float): Float = (nativeLogicalY - originY) / scale
    fun nativeX(vx: Float): Float = originX + vx * scale
    fun nativeY(vy: Float): Float = originY + vy * scale

    private val scissorStack = ArrayList<FloatArray>()

    fun enableScissor(x: Float, y: Float, w: Float, h: Float) {
        val nx = nativeX(x)
        val ny = nativeY(y)
        val nw = w * scale
        val nh = h * scale
        val parent = scissorStack.lastOrNull()
        val rect = if (parent == null) {
            floatArrayOf(nx, ny, nw, nh)
        } else {
            val x0 = max(parent[0], nx)
            val y0 = max(parent[1], ny)
            val x1 = min(parent[0] + parent[2], nx + nw)
            val y1 = min(parent[1] + parent[3], ny + nh)
            floatArrayOf(x0, y0, max(0f, x1 - x0), max(0f, y1 - y0))
        }
        scissorStack.add(rect)
        applyScissor(rect)
    }

    fun disableScissor() {
        if (scissorStack.isNotEmpty()) {
            scissorStack.removeAt(scissorStack.size - 1)
        }
        val top = scissorStack.lastOrNull()
        if (top != null) {
            applyScissor(top)
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
        }
    }

    fun clearScissor() {
        scissorStack.clear()
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
    }

    private fun applyScissor(rect: FloatArray) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
        RenderUtil.doGlScissor(rect[0], rect[1], rect[2], rect[3])
    }

    private inline fun withNativeTextMatrix(block: () -> Unit) {
        GlStateManager.pushMatrix()
        GlStateManager.scale(1f / scale, 1f / scale, 1f)
        GlStateManager.translate(-originX, -originY, 0f)
        try {
            block()
        } finally {
            GlStateManager.popMatrix()
        }
    }

    private fun actualSize(baseSize: Int): Int = max(1, (baseSize * scale * 2f).roundToInt())

    private fun syncFontRevision() {
        val revision = Oxygen.fontmanager.revision
        if (fontRevision != revision) {
            fontRevision = revision
            textFontCache.clear()
            iconFontCache.clear()
        }
    }

    private fun uiFont(baseSize: Int): OFontRenderer {
        syncFontRevision()
        val size = actualSize(baseSize)
        return textFontCache.getOrPut(size) { Oxygen.fontmanager.font(size) }
    }

    private fun iconFont(baseSize: Int): OFontRenderer {
        syncFontRevision()
        val size = actualSize(baseSize)
        return iconFontCache.getOrPut(size) { Oxygen.fontmanager.getFont("icons.ttf", size) }
    }

    fun textWidth(baseSize: Int, text: String, tracking: Float = 0f): Float {
        if (text.isEmpty()) return 0f
        if (scale <= 0f) return trackedWidth(Oxygen.fontmanager.font(baseSize * 2), text, tracking) * 0.5f
        return trackedWidth(uiFont(baseSize), text, tracking * scale) / scale
    }

    fun iconWidth(baseSize: Int, glyph: String): Float {
        if (glyph.isEmpty()) return 0f
        if (scale <= 0f) return Oxygen.fontmanager.getFont("icons.ttf", baseSize * 2).getStringWidth(glyph) * 0.5f
        return iconFont(baseSize).getStringWidth(glyph) / scale
    }

    fun fitText(baseSize: Int, text: String, maxWidth: Float): String {
        if (text.isEmpty() || maxWidth <= 0f) return ""
        if (textWidth(baseSize, text) <= maxWidth) return text
        val font = uiFont(baseSize)
        val ellipsis = "…"
        val ellipsisW = trackedWidth(font, ellipsis, 0f) / scale
        if (ellipsisW >= maxWidth) return ellipsis
        val builder = StringBuilder()
        var width = 0f
        var index = 0
        while (index < text.length) {
            val cp = text.codePointAt(index)
            val glyph = String(Character.toChars(cp))
            val glyphW = trackedWidth(font, glyph, 0f) / scale
            if (width + glyphW + ellipsisW > maxWidth) break
            builder.append(glyph)
            width += glyphW
            index += Character.charCount(cp)
        }
        return builder.append(ellipsis).toString()
    }

    private fun trackedWidth(font: OFontRenderer, text: String, tracking: Float): Float {
        var width = 0f
        var count = 0
        var index = 0
        while (index < text.length) {
            val cp = text.codePointAt(index)
            val glyph = String(Character.toChars(cp))
            width += font.getStringWidth(glyph)
            count++
            index += Character.charCount(cp)
        }
        if (count > 1) {
            width += tracking * (count - 1)
        }
        return width
    }

    private fun drawTrackedInternal(
        font: OFontRenderer, text: String, x: Float, y: Float, color: Int, tracking: Float
    ) {
        if (tracking == 0f) {
            font.drawString(text, x, y, color)
            return
        }
        var penX = x
        var index = 0
        var first = true
        while (index < text.length) {
            val cp = text.codePointAt(index)
            val glyph = String(Character.toChars(cp))
            if (!first) {
                penX += tracking
            }
            font.drawString(glyph, penX, y, color)
            penX += font.getStringWidth(glyph)
            first = false
            index += Character.charCount(cp)
        }
    }

    fun drawText(
        baseSize: Int, text: String, vx: Float, vcy: Float, color: Int, tracking: Float = 0f
    ) {
        if (text.isEmpty()) return
        val font = uiFont(baseSize)
        val nx = nativeX(vx)
        val ny = nativeY(vcy)
        val nativeTracking = tracking * scale
        withNativeTextMatrix {
            drawTrackedInternal(font, text, nx + 1f, ny - font.getHeight() * 0.51f, color, nativeTracking)
        }
    }

    fun drawTextCentered(
        baseSize: Int, text: String, vcx: Float, vcy: Float, color: Int, tracking: Float = 0f
    ) {
        if (text.isEmpty()) return
        val font = uiFont(baseSize)
        val nativeTracking = tracking * scale
        val width = trackedWidth(font, text, nativeTracking)
        val nx = nativeX(vcx)
        val ny = nativeY(vcy)
        withNativeTextMatrix {
            drawTrackedInternal(
                font, text, nx - width / 2f + 1f,
                ny - font.getHeight() * 0.51f, color, nativeTracking
            )
        }
    }

    fun drawTextRight(
        baseSize: Int, text: String, vRight: Float, vcy: Float, color: Int, tracking: Float = 0f
    ) {
        if (text.isEmpty()) return
        val font = uiFont(baseSize)
        val nativeTracking = tracking * scale
        val width = trackedWidth(font, text, nativeTracking)
        val nx = nativeX(vRight)
        val ny = nativeY(vcy)
        withNativeTextMatrix {
            drawTrackedInternal(
                font, text, nx - width + 1f,
                ny - font.getHeight() * 0.51f, color, nativeTracking
            )
        }
    }

    fun drawIcon(baseSize: Int, glyph: String, vcx: Float, vcy: Float, color: Int) {
        if (glyph.isEmpty()) return
        val font = iconFont(baseSize)
        val em = actualSize(baseSize) * 0.5f
        val width = font.getStringWidth(glyph)
        val nx = nativeX(vcx)
        val ny = nativeY(vcy)
        withNativeTextMatrix {
            font.drawString(glyph, nx - width / 2f + 1f, ny - 0.60f * em, color)
        }
    }

    private fun feather(): Float = (0.62f / varPxPerUnit.coerceAtLeast(0.05f)).coerceAtLeast(0.05f)

    private fun arcPoints(segments: Int): FloatArray = arcCache.getOrPut(segments) {
        val arr = FloatArray((segments + 1) * 2)
        for (i in 0..segments) {
            val angle = Math.toRadians(90.0 * i / segments)
            arr[i * 2] = cos(angle).toFloat()
            arr[i * 2 + 1] = sin(angle).toFloat()
        }
        arr
    }

    private fun circlePoints(segments: Int): FloatArray = circleCache.getOrPut(segments) {
        val arr = FloatArray((segments + 1) * 2)
        for (i in 0..segments) {
            val angle = Math.PI * 2.0 * i / segments
            arr[i * 2] = cos(angle).toFloat()
            arr[i * 2 + 1] = sin(angle).toFloat()
        }
        arr
    }

    private inline fun forEachCornerPoint(
        x: Float, y: Float, w: Float, h: Float, r: Float, segments: Int,
        action: (px: Float, py: Float, nx: Float, ny: Float) -> Unit
    ) {
        val arc = arcPoints(segments)
        for (corner in 0 until 4) {
            val cx = if (corner == 0 || corner == 3) x + r else x + w - r
            val cy = if (corner < 2) y + r else y + h - r
            for (i in 0..segments) {
                val c = arc[i * 2]
                val s = arc[i * 2 + 1]
                val nx = when (corner) {
                    0 -> -c
                    1 -> s
                    2 -> c
                    else -> -s
                }
                val ny = when (corner) {
                    0 -> -s
                    1 -> -c
                    2 -> s
                    else -> c
                }
                action(cx + nx * r, cy + ny * r, nx, ny)
            }
        }
    }

    private fun fillRoundedCore(
        x: Float, y: Float, w: Float, h: Float, r: Float, segments: Int, color: Int
    ) {
        setColor(color)
        GL11.glBegin(GL11.GL_TRIANGLE_FAN)
        GL11.glVertex2f(x + w / 2f, y + h / 2f)
        var firstX = 0f
        var firstY = 0f
        var first = true
        forEachCornerPoint(x, y, w, h, r, segments) { px, py, _, _ ->
            if (first) {
                firstX = px
                firstY = py
                first = false
            }
            GL11.glVertex2f(px, py)
        }
        GL11.glVertex2f(firstX, firstY)
        GL11.glEnd()
    }

    private fun ringRounded(
        x: Float, y: Float, w: Float, h: Float, r: Float, segments: Int,
        f: Float, colorInner: Int, colorOuter: Int
    ) {
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
        var firstIx = 0f
        var firstIy = 0f
        var firstOx = 0f
        var firstOy = 0f
        var first = true
        forEachCornerPoint(x, y, w, h, r, segments) { px, py, nx, ny ->
            val ix = px - nx * f
            val iy = py - ny * f
            val ox = px + nx * f
            val oy = py + ny * f
            if (first) {
                firstIx = ix
                firstIy = iy
                firstOx = ox
                firstOy = oy
                first = false
            }
            setColor(colorInner)
            GL11.glVertex2f(ix, iy)
            setColor(colorOuter)
            GL11.glVertex2f(ox, oy)
        }
        if (!first) {
            setColor(colorInner)
            GL11.glVertex2f(firstIx, firstIy)
            setColor(colorOuter)
            GL11.glVertex2f(firstOx, firstOy)
        }
        GL11.glEnd()
    }

    private fun bandRounded(
        x: Float, y: Float, w: Float, h: Float, r: Float, segments: Int,
        offA: Float, colorA: Int, offB: Float, colorB: Int
    ) {
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
        var firstAx = 0f
        var firstAy = 0f
        var firstBx = 0f
        var firstBy = 0f
        var first = true
        forEachCornerPoint(x, y, w, h, r, segments) { px, py, nx, ny ->
            val ax = px + nx * offA
            val ay = py + ny * offA
            val bx = px + nx * offB
            val by = py + ny * offB
            if (first) {
                firstAx = ax
                firstAy = ay
                firstBx = bx
                firstBy = by
                first = false
            }
            setColor(colorA)
            GL11.glVertex2f(ax, ay)
            setColor(colorB)
            GL11.glVertex2f(bx, by)
        }
        if (!first) {
            setColor(colorA)
            GL11.glVertex2f(firstAx, firstAy)
            setColor(colorB)
            GL11.glVertex2f(firstBx, firstBy)
        }
        GL11.glEnd()
    }

    fun drawRect(x: Float, y: Float, w: Float, h: Float, color: Int) {
        drawRoundedRect(x, y, w, h, 0f, color)
    }

    fun drawRoundedRect(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) {
        if (w <= 0f || h <= 0f) return
        if (alphaOf(color) <= 0) return
        val r = min(radius, min(w, h) / 2f).coerceAtLeast(0f)
        val segments = if (r <= 0.01f) 3 else max(4, ceil(r * varPxPerUnit * 1.25f).toInt()).coerceAtMost(18)
        withSmoothShapeState {
            val baseF = min(feather(), min(w, h) * 0.25f)
            val f = if (r > 0.01f) min(baseF, r) else baseF
            val iw = w - 2f * f
            val ih = h - 2f * f
            if (iw > 0.01f && ih > 0.01f) {
                val ir = (r - f).coerceAtLeast(0f).coerceAtMost(min(iw, ih) / 2f)
                fillRoundedCore(x + f, y + f, iw, ih, ir, segments, color)
            }
            ringRounded(x, y, w, h, r, segments, f, color, withAlphaInt(color, 0))
        }
    }

    fun drawRoundedOutline(
        x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int, widthVirtual: Float
    ) {
        if (w <= 0f || h <= 0f) return
        if (alphaOf(color) <= 0) return
        val r = min(radius, min(w, h) / 2f).coerceAtLeast(0f)
        val segments = if (r <= 0.01f) 3 else max(4, ceil(r * varPxPerUnit * 1.25f).toInt()).coerceAtMost(18)
        val wV = (widthVirtual * varPxPerUnit).coerceAtLeast(1f) / varPxPerUnit
        val half = wV / 2f
        val f = min(feather(), wV * 0.5f)
        withSmoothShapeState {
            val c0 = withAlphaInt(color, 0)
            if (wV > 2f * f) {
                bandRounded(x, y, w, h, r, segments, -(half + f), c0, -(half - f), color)
                bandRounded(x, y, w, h, r, segments, -(half - f), color, half - f, color)
                bandRounded(x, y, w, h, r, segments, half - f, color, half + f, c0)
            } else {
                bandRounded(x, y, w, h, r, segments, -(half + f), c0, 0f, color)
                bandRounded(x, y, w, h, r, segments, 0f, color, half + f, c0)
            }
        }
    }

    fun drawCircle(cx: Float, cy: Float, radius: Float, color: Int) {
        if (radius <= 0f) return
        if (alphaOf(color) <= 0) return
        val segments = max(10, ceil(radius * 1.4f).toInt()).coerceAtMost(48)
        val pts = circlePoints(segments)
        withSmoothShapeState {
            val f = min(feather(), radius * 0.5f)
            val inner = radius - f
            if (inner > 0.01f) {
                setColor(color)
                GL11.glBegin(GL11.GL_TRIANGLE_FAN)
                GL11.glVertex2f(cx, cy)
                for (i in 0..segments) {
                    val c = pts[i * 2]
                    val s = pts[i * 2 + 1]
                    GL11.glVertex2f(cx + c * inner, cy + s * inner)
                }
                GL11.glEnd()
            }
            val outer = radius + f
            val c0 = withAlphaInt(color, 0)
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
            for (i in 0..segments) {
                val c = pts[i * 2]
                val s = pts[i * 2 + 1]
                setColor(color)
                GL11.glVertex2f(cx + c * inner, cy + s * inner)
                setColor(c0)
                GL11.glVertex2f(cx + c * outer, cy + s * outer)
            }
            GL11.glEnd()
        }
    }

    fun drawCircleOutline(cx: Float, cy: Float, radius: Float, color: Int, widthVirtual: Float) {
        if (radius <= 0f) return
        if (alphaOf(color) <= 0) return
        val wV = (widthVirtual * varPxPerUnit).coerceAtLeast(1f) / varPxPerUnit
        val half = wV / 2f
        val f = min(feather(), wV * 0.5f)
        val segments = max(16, ceil(radius * 1.6f).toInt()).coerceAtMost(64)
        val pts = circlePoints(segments)
        withSmoothShapeState {
            val c0 = withAlphaInt(color, 0)
            val rIn = (radius - half).coerceAtLeast(0f)
            val rOut = radius + half
            if (wV > 2f * f) {
                drawCircleBand(pts, segments, cx, cy, (rIn - f).coerceAtLeast(0f), c0, rIn + f, color)
                drawCircleBand(pts, segments, cx, cy, rIn + f, color, rOut - f, color)
                drawCircleBand(pts, segments, cx, cy, rOut - f, color, rOut + f, c0)
            } else {
                drawCircleBand(pts, segments, cx, cy, (rIn - f).coerceAtLeast(0f), c0, radius, color)
                drawCircleBand(pts, segments, cx, cy, radius, color, rOut + f, c0)
            }
        }
    }

    private fun drawCircleBand(
        pts: FloatArray, segments: Int, cx: Float, cy: Float,
        rA: Float, colorA: Int, rB: Float, colorB: Int
    ) {
        if (rB <= rA + 0.0001f) return
        if (alphaOf(colorA) <= 0 && alphaOf(colorB) <= 0) return
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
        for (i in 0..segments) {
            val c = pts[i * 2]
            val s = pts[i * 2 + 1]
            setColor(colorA)
            GL11.glVertex2f(cx + c * rA, cy + s * rA)
            setColor(colorB)
            GL11.glVertex2f(cx + c * rB, cy + s * rB)
        }
        GL11.glEnd()
    }

    fun drawSoftShadow(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        colorRgb: Int, strength: Float, offsetY: Float, spreadStep: Float, layers: Int = 4
    ) {
        if (w <= 0f || h <= 0f || strength <= 0.001f || layers <= 0) return
        val n = layers.coerceIn(1, 12)
        var total = 0f
        for (i in 1..n) total += i.toFloat()
        for (i in n downTo 1) {
            val spread = i * spreadStep
            val weight = (n - i + 1).toFloat() / total
            drawRoundedRect(
                x - spread, y - spread + offsetY,
                w + spread * 2f, h + spread * 2f,
                radius + spread,
                withAlpha(colorRgb, strength * weight)
            )
        }
    }

    fun drawGradient4(
        x: Float, y: Float, w: Float, h: Float,
        topLeft: Int, topRight: Int, bottomRight: Int, bottomLeft: Int
    ) {
        if (w <= 0f || h <= 0f) return
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        val hadCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.disableTexture2D()
        GlStateManager.disableCull()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.shadeModel(7425)
        try {
            GL11.glBegin(GL11.GL_QUADS)
            setColor(topLeft); GL11.glVertex2f(x, y)
            setColor(bottomLeft); GL11.glVertex2f(x, y + h)
            setColor(bottomRight); GL11.glVertex2f(x + w, y + h)
            setColor(topRight); GL11.glVertex2f(x + w, y)
            GL11.glEnd()
        } finally {
            GlStateManager.shadeModel(7424)
            GlStateManager.color(1f, 1f, 1f, 1f)
            if (hadTexture) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
            if (hadCull) GlStateManager.enableCull() else GlStateManager.disableCull()
        }
    }

    fun drawHorizontalGradient(x: Float, y: Float, w: Float, h: Float, left: Int, right: Int) {
        drawGradient4(x, y, w, h, left, right, right, left)
    }

    fun drawVerticalGradient(x: Float, y: Float, w: Float, h: Float, top: Int, bottom: Int) {
        drawGradient4(x, y, w, h, top, top, bottom, bottom)
    }

    fun coverRoundedCorners(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) {
        val r = min(radius, min(w, h) / 2f).coerceAtLeast(0f)
        if (r <= 0.01f) return
        if (alphaOf(color) <= 0) return
        val segments = max(4, ceil(r * 1.2f).toInt()).coerceAtMost(20)
        val arc = arcPoints(segments)
        val f = min(feather(), r * 0.5f)
        val rSolid = (r - f).coerceAtLeast(0f)
        val rFade = r + f
        withSmoothShapeState {
            val c0 = withAlphaInt(color, 0)
            for (corner in 0 until 4) {
                val cornerX = if (corner == 0 || corner == 3) x else x + w
                val cornerY = if (corner < 2) y else y + h
                val cx = if (corner == 0 || corner == 3) x + r else x + w - r
                val cy = if (corner < 2) y + r else y + h - r

                setColor(color)
                GL11.glBegin(GL11.GL_TRIANGLE_FAN)
                GL11.glVertex2f(cornerX, cornerY)
                var firstX = 0f
                var firstY = 0f
                for (i in 0..segments) {
                    val nx = arcNormalX(corner, arc[i * 2], arc[i * 2 + 1])
                    val ny = arcNormalY(corner, arc[i * 2], arc[i * 2 + 1])
                    val px = cx + nx * rSolid
                    val py = cy + ny * rSolid
                    if (i == 0) {
                        firstX = px
                        firstY = py
                    }
                    GL11.glVertex2f(px, py)
                }
                GL11.glVertex2f(firstX, firstY)
                GL11.glEnd()

                GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
                for (i in 0..segments) {
                    val nx = arcNormalX(corner, arc[i * 2], arc[i * 2 + 1])
                    val ny = arcNormalY(corner, arc[i * 2], arc[i * 2 + 1])
                    setColor(color)
                    GL11.glVertex2f(cx + nx * rSolid, cy + ny * rSolid)
                    setColor(c0)
                    GL11.glVertex2f(cx + nx * rFade, cy + ny * rFade)
                }
                GL11.glEnd()
            }
        }
    }

    private fun arcNormalX(corner: Int, c: Float, s: Float): Float = when (corner) {
        0 -> -c
        1 -> s
        2 -> c
        else -> -s
    }

    private fun arcNormalY(corner: Int, c: Float, s: Float): Float = when (corner) {
        0 -> -s
        1 -> -c
        2 -> s
        else -> c
    }

    fun drawRoundedHorizontalGradient(x: Float, y: Float, w: Float, h: Float, radius: Float, stops: IntArray) {
        if (w <= 0f || h <= 0f || stops.isEmpty()) return
        val r = min(radius, h / 2f).coerceAtLeast(0f)
        val steps = ceil(w).toInt().coerceIn(1, 600)
        val half = h / 2f
        val f = min(feather(), h * 0.25f)
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        val hadCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.disableTexture2D()
        GlStateManager.disableCull()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.shadeModel(7425)
        try {
            GL11.glBegin(GL11.GL_QUADS)
            for (i in 0 until steps) {
                val x0 = x + w * i / steps
                val x1 = x + w * (i + 1) / steps
                val t0 = (i.toFloat() / steps).coerceIn(0f, 1f)
                val t1 = ((i + 1).toFloat() / steps).coerceIn(0f, 1f)
                val hh = pillHalfHeight((x0 + x1) / 2f, x, w, r, half)
                if (hh <= 0.01f) continue
                val body = (hh - f).coerceAtLeast(0f)
                val cL = sampleStops(stops, t0)
                val cR = sampleStops(stops, t1)
                val cL0 = withAlphaInt(cL, 0)
                val cR0 = withAlphaInt(cR, 0)
                val yc = y + half

                if (body < hh) {
                    setColor(cL0); GL11.glVertex2f(x0, yc - hh)
                    setColor(cL); GL11.glVertex2f(x0, yc - body)
                    setColor(cR); GL11.glVertex2f(x1, yc - body)
                    setColor(cR0); GL11.glVertex2f(x1, yc - hh)
                }
                setColor(cL); GL11.glVertex2f(x0, yc - body)
                setColor(cL); GL11.glVertex2f(x0, yc + body)
                setColor(cR); GL11.glVertex2f(x1, yc + body)
                setColor(cR); GL11.glVertex2f(x1, yc - body)
                if (body < hh) {
                    setColor(cL); GL11.glVertex2f(x0, yc + body)
                    setColor(cL0); GL11.glVertex2f(x0, yc + hh)
                    setColor(cR0); GL11.glVertex2f(x1, yc + hh)
                    setColor(cR); GL11.glVertex2f(x1, yc + body)
                }
            }
            GL11.glEnd()
        } finally {
            GlStateManager.shadeModel(7424)
            GlStateManager.color(1f, 1f, 1f, 1f)
            if (hadTexture) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
            if (hadCull) GlStateManager.enableCull() else GlStateManager.disableCull()
        }
    }

    fun drawRoundedHsvSquare(x: Float, y: Float, w: Float, h: Float, radius: Float, hue: Float) {
        if (w <= 0f || h <= 0f) return
        val r = min(radius, min(w, h) / 2f).coerceAtLeast(0f)
        val f = min(feather(), min(w, h) * 0.2f)
        val steps = ceil(w).toInt().coerceIn(1, 500)
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        val hadCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.disableTexture2D()
        GlStateManager.disableCull()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.shadeModel(7425)
        try {
            GL11.glBegin(GL11.GL_QUADS)
            for (i in 0 until steps) {
                val x0 = x + w * i / steps
                val x1 = x + w * (i + 1) / steps
                val xm = (x0 + x1) / 2f

                val dx = when {
                    xm < x + r -> (x + r) - xm
                    xm > x + w - r -> xm - (x + w - r)
                    else -> 0f
                }
                val inset = if (dx >= r || r <= 0.01f) 0f else r - sqrt(max(0f, r * r - dx * dx))
                val yt = y + inset
                val yb = y + h - inset
                if (yb - yt <= 0.05f) continue

                val aL = (((x0 - x).coerceAtMost(x + w - x0)) / f).coerceIn(0f, 1f)
                val aR = (((x1 - x).coerceAtMost(x + w - x1)) / f).coerceIn(0f, 1f)

                val rgbL = Color.HSBtoRGB(hue, ((x0 - x) / w).coerceIn(0f, 1f), 1f) and 0xFFFFFF
                val rgbR = Color.HSBtoRGB(hue, ((x1 - x) / w).coerceIn(0f, 1f), 1f) and 0xFFFFFF

                val tight = (yb - yt) <= 2f * f
                val topInner = if (tight) (yt + yb) / 2f else yt + f
                val botInner = if (tight) (yt + yb) / 2f else yb - f

                if (topInner > yt + 0.001f) {
                    setColor(hsvVertex(rgbL, yt, y, h, 0f)); GL11.glVertex2f(x0, yt)
                    setColor(hsvVertex(rgbL, topInner, y, h, aL)); GL11.glVertex2f(x0, topInner)
                    setColor(hsvVertex(rgbR, topInner, y, h, aR)); GL11.glVertex2f(x1, topInner)
                    setColor(hsvVertex(rgbR, yt, y, h, 0f)); GL11.glVertex2f(x1, yt)
                }
                if (botInner > topInner + 0.001f) {
                    setColor(hsvVertex(rgbL, topInner, y, h, aL)); GL11.glVertex2f(x0, topInner)
                    setColor(hsvVertex(rgbL, botInner, y, h, aL)); GL11.glVertex2f(x0, botInner)
                    setColor(hsvVertex(rgbR, botInner, y, h, aR)); GL11.glVertex2f(x1, botInner)
                    setColor(hsvVertex(rgbR, topInner, y, h, aR)); GL11.glVertex2f(x1, topInner)
                }
                if (yb > botInner + 0.001f) {
                    setColor(hsvVertex(rgbL, botInner, y, h, aL)); GL11.glVertex2f(x0, botInner)
                    setColor(hsvVertex(rgbL, yb, y, h, 0f)); GL11.glVertex2f(x0, yb)
                    setColor(hsvVertex(rgbR, yb, y, h, 0f)); GL11.glVertex2f(x1, yb)
                    setColor(hsvVertex(rgbR, botInner, y, h, aR)); GL11.glVertex2f(x1, botInner)
                }
            }
            GL11.glEnd()
        } finally {
            GlStateManager.shadeModel(7424)
            GlStateManager.color(1f, 1f, 1f, 1f)
            if (hadTexture) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
            if (hadCull) GlStateManager.enableCull() else GlStateManager.disableCull()
        }
    }

    private fun hsvVertex(rgb: Int, py: Float, y: Float, h: Float, alpha: Float): Int {
        val v = (1f - (py - y) / h).coerceIn(0f, 1f)
        val r = (((rgb shr 16) and 0xFF) * v).roundToInt().coerceIn(0, 255)
        val g = (((rgb shr 8) and 0xFF) * v).roundToInt().coerceIn(0, 255)
        val b = ((rgb and 0xFF) * v).roundToInt().coerceIn(0, 255)
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun pillHalfHeight(px: Float, x: Float, w: Float, r: Float, half: Float): Float {
        if (r <= 0.01f) return half
        val dx = when {
            px < x + r -> (x + r) - px
            px > x + w - r -> px - (x + w - r)
            else -> 0f
        }
        if (dx >= r) return (half - r).coerceAtLeast(0f)
        return (half - r).coerceAtLeast(0f) + sqrt(max(0f, r * r - dx * dx))
    }

    private fun sampleStops(stops: IntArray, t: Float): Int {
        if (stops.size == 1) return stops[0]
        val scaled = t.coerceIn(0f, 1f) * (stops.size - 1)
        val index = scaled.toInt().coerceAtMost(stops.size - 2)
        val local = scaled - index
        return lerpColor(stops[index], stops[index + 1], local)
    }

    private fun spriteFor(block: Block): TextureAtlasSprite? {
        if (blockSpriteCache.containsKey(block)) {
            return blockSpriteCache[block]
        }
        val sprite = try {
            mc.blockRendererDispatcher.blockModelShapes.getTexture(block.defaultState)
        } catch (_: Throwable) {
            null
        }
        blockSpriteCache[block] = sprite
        return sprite
    }

    fun drawBlockIcon(block: Block, x: Float, y: Float, w: Float, h: Float, tint: Int = 0xFFFFFFFF.toInt()) {
        val sprite = spriteFor(block)
        if (sprite == null) {
            drawRoundedRect(x, y, w, h, 2f, 0xFF888888.toInt())
            return
        }
        drawSpriteIcon(sprite, x, y, w, h, tint)
    }

    fun drawItemIcon(stack: ItemStack, x: Float, y: Float, w: Float, h: Float, tint: Int = 0xFFFFFFFF.toInt()) {
        val item = stack.item
        if (item is ItemBlock) {
            drawBlockIcon(item.block, x, y, w, h, tint)
            return
        }
        val sprite = try {
            mc.renderItem.itemModelMesher.getParticleIcon(item, stack.itemDamage)
        } catch (_: Throwable) {
            null
        }
        if (sprite == null) {
            drawRoundedRect(x, y, w, h, 2f, 0xFF888888.toInt())
            return
        }
        drawSpriteIcon(sprite, x, y, w, h, tint)
    }

    private fun drawSpriteIcon(sprite: TextureAtlasSprite, x: Float, y: Float, w: Float, h: Float, tint: Int) {
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        GlStateManager.enableTexture2D()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(
            ((tint shr 16) and 0xFF) / 255f,
            ((tint shr 8) and 0xFF) / 255f,
            (tint and 0xFF) / 255f,
            ((tint ushr 24) and 0xFF) / 255f
        )
        try {
            mc.textureManager.bindTexture(TextureMap.locationBlocksTexture)
            GL11.glBegin(GL11.GL_QUADS)
            GL11.glTexCoord2f(sprite.minU, sprite.minV); GL11.glVertex2f(x, y)
            GL11.glTexCoord2f(sprite.minU, sprite.maxV); GL11.glVertex2f(x, y + h)
            GL11.glTexCoord2f(sprite.maxU, sprite.maxV); GL11.glVertex2f(x + w, y + h)
            GL11.glTexCoord2f(sprite.maxU, sprite.minV); GL11.glVertex2f(x + w, y)
            GL11.glEnd()
        } finally {
            GlStateManager.color(1f, 1f, 1f, 1f)
            if (!hadTexture) {
                GlStateManager.disableTexture2D()
            }
        }
    }

    private inline fun withSmoothShapeState(block: () -> Unit) {
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        val hadCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.disableTexture2D()
        GlStateManager.disableCull()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.shadeModel(7425)
        try {
            block()
        } finally {
            GlStateManager.shadeModel(7424)
            GlStateManager.color(1f, 1f, 1f, 1f)
            if (hadTexture) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
            if (hadCull) GlStateManager.enableCull() else GlStateManager.disableCull()
        }
    }

    fun setColor(color: Int) {
        GlStateManager.color(
            ((color shr 16) and 0xFF) / 255f,
            ((color shr 8) and 0xFF) / 255f,
            (color and 0xFF) / 255f,
            ((color ushr 24) and 0xFF) / 255f
        )
    }
}
