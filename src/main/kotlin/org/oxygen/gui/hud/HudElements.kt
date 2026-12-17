package org.oxygen.gui.hud

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.gui.clickgui.flat.withAlpha as flatAlpha
import org.oxygen.module.modules.client.HUD
import org.oxygen.utils.render.BlurEngine
import org.oxygen.utils.render.ColorUtils
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.resources.I18n
import net.minecraft.potion.Potion
import net.minecraft.util.EnumChatFormatting
import org.lwjgl.opengl.GL11
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

fun withAlpha(color: Color, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return (color.rgb and 0xFFFFFF) or (a shl 24)
}

class LogoHudElement(private val hud: HUD) : HudElement("logo", "Watermark", 3f, 3f) {

    override fun render(sr: ScaledResolution): Boolean {
        if (!hud.watermark) {
            setSize(0f, 0f)
            return false
        }
        setSize(98f, 66f)
        if (!placed) {
            placeDefault(3f, 3f, sr)
        }

        val useBlur = hud.blur && BlurEngine.isAvailable()

        val blurred = useBlur && BlurEngine.panel(x, y, 98f, 60f)
            .tint(withAlpha(Color(0x25, 0x22, 0x29), 0.62f))
            .round(3f)
            .draw()
        if (!blurred) {
            RenderUtil.drawRoundedRect2(
                x, y, x + 98f, y + 60f,
                Color(255, 255, 255, 120).rgb, Color(255, 255, 255, 120).rgb
            )
        }

        val logoColor = if (blurred)
            RenderUtil.reAlpha(ColorUtils.WHITE.color, 0.75f)
        else
            RenderUtil.reAlpha(ColorUtils.BLACK.color, 0.75f)

        val fontmanager = Oxygen.fontmanager
        fontmanager.font(40).drawString(Oxygen.NAME.uppercase(), x + 7f, y + 2f, logoColor)
        RenderUtil.drawRect(
            (x + 1f).toDouble(), (y + 33f).toDouble(),
            (x + 97f).toDouble(), (y + 32f).toDouble(), logoColor
        )

        val player = mc.thePlayer
        val pos = if (player != null) {
            "X:" + String.format("%.0f", player.posX) +
                    " Y:" + String.format("%.0f", player.posY) +
                    " Z:" + String.format("%.0f", player.posZ)
        } else {
            "X:0 Y:0 Z:0"
        }
        fontmanager.font(20).drawString(pos, x + 2.5f, y + 34f, logoColor)
        fontmanager.font(20).drawString("FPS:" + Minecraft.getDebugFPS(), x + 2.5f, y + 46f, logoColor)
        return true
    }
}

class ModListHudElement(private val hud: HUD) : HudElement("modlist", "ModList", 0f, 2f) {

    companion object {
        private const val ROW_H = 16f
        private const val TEXT_SIZE = 23
        private const val PADDING_LEFT = 4.75f
        private const val PADDING_RIGHT = 3.75f
        private const val VALUE_GAP = 2.75f
        private const val LINE_W = 0.5f
        private const val LINE_GLOW = 2f
        private const val LINE_GLOW_ALPHA = 0.16f

        private const val SLIDE_DISTANCE = 13.5f

        private const val ANIM_SPEED = 12f

        private const val SETTLED = 0.999f

        private const val TINT_BLUR = 0x9E252229.toInt()

        private const val BG_NO_BLUR_RGB = 0xFF0F0C12.toInt()
        private const val BG_NO_BLUR_ALPHA = 0.62f

        private const val TEXT_NAME = 0xFFFFFFFF.toInt()
        private const val TEXT_VALUE = 0xFFB4B4B4.toInt()

        private const val ACCENT_LINE = 0xFFFFFFFF.toInt()

        private const val GLOW_EDGE = 0.55f
        private const val GLOW_STEP = 1f
        private const val GLOW_SCALE = 0.68f
    }

    private data class RowSpec(
        val text: String,
        val name: String,
        val displayName: String?,
        val nameW: Float,
        val valueW: Float,
        val bgWidth: Float
    )

    private class ModListRow(val text: String) {
        var name = ""
        var displayName: String? = null
        var nameW = 0f
        var valueW = 0f
        var bgWidth = 0f

        var progress = 0f

        var order = -1
    }

    private val rows = LinkedHashMap<String, ModListRow>()
    private var lastFrameNanos = 0L
    private var displayMaxWidth = 0f

    override fun render(sr: ScaledResolution): Boolean {
        val font = Oxygen.fontmanager.font(TEXT_SIZE)
        val textH = font.getHeight().toFloat()

        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else ((now - lastFrameNanos) / 1e9f).coerceIn(0f, 0.1f)
        lastFrameNanos = now
        val t = 1f - exp(-dt * ANIM_SPEED)

        val target = if (hud.array)
            Oxygen.moduleManager.getEnableMods()
                .filter { !isBlacklisted(it) }
                .map { specOf(it, font) }
                .sortedByDescending { it.bgWidth }
        else emptyList()
        val targetSet = HashSet<String>(target.size)
        target.forEach { targetSet.add(it.text) }

        val iterator = rows.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in targetSet) {
                entry.value.progress -= entry.value.progress * t
                if (entry.value.progress < 0.02f) {
                    iterator.remove()
                }
            }
        }
        target.forEach { spec ->
            val state = rows.getOrPut(spec.text) { ModListRow(spec.text) }
            state.name = spec.name
            state.displayName = spec.displayName
            state.nameW = spec.nameW
            state.valueW = spec.valueW
            state.bgWidth = spec.bgWidth
            state.progress += (1f - state.progress) * t
        }
        if (rows.isEmpty()) {
            setSize(0f, 0f)
            return false
        }

        val ordered = ArrayList<ModListRow>(rows.size)
        target.forEach { spec -> rows[spec.text]?.let { ordered.add(it) } }
        rows.values.filter { it.text !in targetSet }
            .sortedBy { it.order }
            .forEach { row ->
                val index = if (row.order < 0) ordered.size else row.order.coerceIn(0, ordered.size)
                ordered.add(index, row)
            }
        ordered.forEachIndexed { index, row -> row.order = index }

        val exitMax = rows.values.filter { it.text !in targetSet }.maxOfOrNull { it.bgWidth } ?: 0f
        val targetMaxWidth = max(target.maxOfOrNull { it.bgWidth } ?: 0f, exitMax)
        displayMaxWidth += (targetMaxWidth - displayMaxWidth) * t

        var totalHeight = 0f
        ordered.forEach { totalHeight += ROW_H * it.progress }

        setSize(displayMaxWidth + LINE_W, totalHeight)
        if (!placed) {
            placeDefault((sr.scaledWidth - 120f).coerceAtLeast(0f), 2f, sr)
        } else {
            updatePosition(sr)
        }

        val factorY = mc.displayHeight.toFloat() / sr.scaledHeight.coerceAtLeast(1)
        val basePx = (y * factorY).roundToInt()
        val bounds = FloatArray(ordered.size + 1)
        bounds[0] = basePx / factorY
        var cum = 0f
        ordered.forEachIndexed { index, row ->
            cum += ROW_H * row.progress
            bounds[index + 1] = (basePx + (cum * factorY).roundToInt()) / factorY
        }
        val lineHeight = bounds[ordered.size] - bounds[0]

        val useBlur = hud.blur && BlurEngine.isAvailable()
        val glowSpec = if (hud.glow) BlurEngine.glow else null
        val glowOn = glowSpec != null && glowSpec.size > 0f && glowSpec.opacity > 0f
        val rightEdge = x + displayMaxWidth

        if (useBlur) {
            ordered.forEachIndexed { index, row ->
                val top = bounds[index]
                val bottom = bounds[index + 1]
                val h = bottom - top
                if (h <= 0f) return@forEachIndexed
                val p = row.progress
                val slide = (1f - p) * SLIDE_DISTANCE
                val bgX = rightEdge + slide - row.bgWidth
                BlurEngine.panel(bgX, top, row.bgWidth, h)
                    .tint(TINT_BLUR)
                    .noGlow()
                    .draw()
            }
        }

        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        try {
            if (!useBlur) {
                ordered.forEachIndexed { index, row ->
                    val top = bounds[index]
                    val bottom = bounds[index + 1]
                    val h = bottom - top
                    if (h <= 0.001f) return@forEachIndexed
                    val p = row.progress
                    val slide = (1f - p) * SLIDE_DISTANCE
                    val bgX = rightEdge + slide - row.bgWidth
                    fillQuad(
                        bgX, top, bgX + row.bgWidth, bottom,
                        flatAlpha(BG_NO_BLUR_RGB, BG_NO_BLUR_ALPHA * p)
                    )
                }
            }

            if (glowOn) {
                drawStaircaseGlow(ordered, bounds, rightEdge)
            }

            val lineTop = bounds[0]
            val lineBottom = lineTop + lineHeight
            fillGradientQuad(
                rightEdge - LINE_GLOW, lineTop, rightEdge, lineBottom,
                flatAlpha(ACCENT_LINE, 0f), flatAlpha(ACCENT_LINE, LINE_GLOW_ALPHA)
            )
            fillGradientQuad(
                rightEdge + LINE_W, lineTop, rightEdge + LINE_W + LINE_GLOW, lineBottom,
                flatAlpha(ACCENT_LINE, LINE_GLOW_ALPHA), flatAlpha(ACCENT_LINE, 0f)
            )
            fillQuad(rightEdge, lineTop, rightEdge + LINE_W, lineBottom, ACCENT_LINE)

            val textOffset = (ROW_H - textH) * 0.5f
            ordered.forEachIndexed { index, row ->
                val p = row.progress
                val top = bounds[index]
                val bottom = bounds[index + 1]
                val h = bottom - top
                if (h <= 0.001f) return@forEachIndexed
                val slide = (1f - p) * SLIDE_DISTANCE
                val bgX = rightEdge + slide - row.bgWidth
                val textX = bgX + PADDING_LEFT
                val textY = top + textOffset
                val clipped = p < SETTLED
                if (clipped) {
                    val clipLeft = min(x, bgX) - 2f
                    val clipRight = rightEdge + SLIDE_DISTANCE + 4f
                    beginClip(clipLeft, top, clipRight - clipLeft, h)
                }
                font.drawString(row.name, textX, textY, RenderUtil.reAlpha(TEXT_NAME, p))
                val display = row.displayName
                if (display != null) {
                    font.drawString(
                        display, textX + row.nameW + VALUE_GAP, textY,
                        RenderUtil.reAlpha(TEXT_VALUE, p)
                    )
                }
                if (clipped) endClip()
            }
        } finally {
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
            GlStateManager.shadeModel(7424)
            GlStateManager.color(1f, 1f, 1f, 1f)
            GlStateManager.enableTexture2D()
            GlStateManager.enableDepth()
        }
        return true
    }

    private fun fillQuad(x0: Float, y0: Float, x1: Float, y1: Float, argb: Int) {
        if (x1 <= x0 || y1 <= y0) return
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.disableTexture2D()
        GlStateManager.shadeModel(7424)
        GlStateManager.color(
            ((argb shr 16) and 0xFF) / 255f,
            ((argb shr 8) and 0xFF) / 255f,
            (argb and 0xFF) / 255f,
            ((argb ushr 24) and 0xFF) / 255f
        )
        GL11.glBegin(GL11.GL_QUADS)
        GL11.glVertex2f(x0, y0)
        GL11.glVertex2f(x0, y1)
        GL11.glVertex2f(x1, y1)
        GL11.glVertex2f(x1, y0)
        GL11.glEnd()
        GlStateManager.color(1f, 1f, 1f, 1f)
        GlStateManager.enableTexture2D()
    }

    private fun fillGradientQuad(x0: Float, y0: Float, x1: Float, y1: Float, leftArgb: Int, rightArgb: Int) {
        if (x1 <= x0 || y1 <= y0) return
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.disableTexture2D()
        GlStateManager.shadeModel(7425)
        GL11.glBegin(GL11.GL_QUADS)
        GlStateManager.color(
            ((leftArgb shr 16) and 0xFF) / 255f,
            ((leftArgb shr 8) and 0xFF) / 255f,
            (leftArgb and 0xFF) / 255f,
            ((leftArgb ushr 24) and 0xFF) / 255f
        )
        GL11.glVertex2f(x0, y0)
        GL11.glVertex2f(x0, y1)
        GlStateManager.color(
            ((rightArgb shr 16) and 0xFF) / 255f,
            ((rightArgb shr 8) and 0xFF) / 255f,
            (rightArgb and 0xFF) / 255f,
            ((rightArgb ushr 24) and 0xFF) / 255f
        )
        GL11.glVertex2f(x1, y1)
        GL11.glVertex2f(x1, y0)
        GL11.glEnd()
        GlStateManager.shadeModel(7424)
        GlStateManager.color(1f, 1f, 1f, 1f)
        GlStateManager.enableTexture2D()
    }

    private fun beginClip(left: Float, top: Float, width: Float, height: Float) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
        RenderUtil.doGlScissor(left, top, width, height)
    }

    private fun endClip() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
    }

    private fun drawStaircaseGlow(
        ordered: List<ModListRow>,
        bounds: FloatArray,
        rightEdge: Float
    ) {
        val glow = BlurEngine.glow ?: return
        if (!hud.glow) return
        val color = glow.color and 0xFFFFFF
        val size = glow.size * GLOW_SCALE
        val opacity = glow.opacity
        if (size <= 0f || opacity <= 0f) return
        val n = ordered.size
        if (n == 0) return

        val lefts = FloatArray(n)
        for (i in 0 until n) {
            val row = ordered[i]
            lefts[i] = rightEdge + (1f - row.progress) * SLIDE_DISTANCE - row.bgWidth
        }
        val cr = ((color shr 16) and 0xFF) / 255f
        val cg = ((color shr 8) and 0xFF) / 255f
        val cb = (color and 0xFF) / 255f
        val maxD2 = size * size
        val maxWorldX = rightEdge

        fun alphaAt(x: Float, y: Float, peak: Float): Float {
            var d2 = maxD2
            for (i in 0 until n) {
                val l = lefts[i]
                val t = bounds[i]
                val b = bounds[i + 1]
                if (x > l && x < maxWorldX && y > t && y < b) return 0f
                val dx = when {
                    x < l -> l - x
                    x > maxWorldX -> x - maxWorldX
                    else -> 0f
                }
                val dy = when {
                    y < t -> t - y
                    y > b -> y - b
                    else -> 0f
                }
                val dd = dx * dx + dy * dy
                if (dd < d2) d2 = dd
            }
            if (d2 >= maxD2) return 0f
            val k = 1f - sqrt(d2) / size
            return peak * k * k
        }

        val hadCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.disableTexture2D()
        GlStateManager.disableCull()
        GlStateManager.shadeModel(7425)
        try {
            GL11.glBegin(GL11.GL_TRIANGLES)
            for (index in 0 until n) {
                val p = ordered[index].progress
                val peak = opacity * GLOW_EDGE * p
                val top = bounds[index]
                val bottom = bounds[index + 1]
                if (peak <= 0.001f || bottom - top <= 0.001f) continue
                val left = lefts[index]
                var minLeft = left
                if (index > 0) minLeft = min(minLeft, lefts[index - 1])
                if (index + 1 < n) minLeft = min(minLeft, lefts[index + 1])
                emitGlowGrid(minLeft - size, left, top, bottom, peak, cr, cg, cb) { x, y, pk ->
                    alphaAt(x, y, pk)
                }
            }
            val lastPeak = opacity * GLOW_EDGE * ordered[n - 1].progress
            if (lastPeak > 0.001f) {
                val bottom = bounds[n]
                emitGlowGrid(
                    lefts[n - 1] - size, rightEdge, bottom, bottom + size, lastPeak, cr, cg, cb
                ) { x, y, pk -> alphaAt(x, y, pk) }
            }
            GL11.glEnd()
        } finally {
            GlStateManager.shadeModel(7424)
            GlStateManager.color(1f, 1f, 1f, 1f)
            if (hadCull) GlStateManager.enableCull()
            GlStateManager.enableTexture2D()
        }
    }

    private inline fun emitGlowGrid(
        x0: Float, x1: Float, y0: Float, y1: Float, peak: Float,
        cr: Float, cg: Float, cb: Float,
        alphaAt: (Float, Float, Float) -> Float
    ) {
        val w = x1 - x0
        val h = y1 - y0
        if (w <= 0.001f || h <= 0.001f) return
        val nx = max(1, ceil(w / GLOW_STEP).toInt())
        val ny = max(1, ceil(h / GLOW_STEP).toInt())
        val alphas = FloatArray((nx + 1) * (ny + 1))
        for (iy in 0..ny) {
            val y = y0 + h * iy / ny
            for (ix in 0..nx) {
                val x = x0 + w * ix / nx
                alphas[iy * (nx + 1) + ix] = alphaAt(x, y, peak)
            }
        }
        for (iy in 0 until ny) {
            val ya = y0 + h * iy / ny
            val yb = y0 + h * (iy + 1) / ny
            for (ix in 0 until nx) {
                val a00 = alphas[iy * (nx + 1) + ix]
                val a10 = alphas[iy * (nx + 1) + ix + 1]
                val a11 = alphas[(iy + 1) * (nx + 1) + ix + 1]
                val a01 = alphas[(iy + 1) * (nx + 1) + ix]
                if (a00 <= 0.0005f && a10 <= 0.0005f && a11 <= 0.0005f && a01 <= 0.0005f) continue
                val xa = x0 + w * ix / nx
                val xb = x0 + w * (ix + 1) / nx
                GlStateManager.color(cr, cg, cb, a00); GL11.glVertex2f(xa, ya)
                GlStateManager.color(cr, cg, cb, a10); GL11.glVertex2f(xb, ya)
                GlStateManager.color(cr, cg, cb, a11); GL11.glVertex2f(xb, yb)
                GlStateManager.color(cr, cg, cb, a00); GL11.glVertex2f(xa, ya)
                GlStateManager.color(cr, cg, cb, a11); GL11.glVertex2f(xb, yb)
                GlStateManager.color(cr, cg, cb, a01); GL11.glVertex2f(xa, yb)
            }
        }
    }

    private fun specOf(m: Module, font: org.oxygen.gui.font.OFontRenderer): RowSpec {
        val name = m.name
        val display: String? = m.displayName.takeIf { it.isNotEmpty() }
        val nameW = font.getStringWidth(name).toFloat()
        val valueW = if (display != null) font.getStringWidth(display).toFloat() else 0f
        val bgWidth = PADDING_LEFT + PADDING_RIGHT + nameW + if (display != null) VALUE_GAP + valueW else 0f
        val text = if (display == null) name else "$name $display"
        return RowSpec(text, name, display, nameW, valueW, bgWidth)
    }

    private fun isBlacklisted(mod: Module): Boolean = when (mod.category) {
        Category.Render, Category.ClientSetting -> true
        else -> false
    }
}

class PotionHudElement(private val hud: HUD) : HudElement("potions", "PotionStatus", 0f, 0f) {

    override fun render(sr: ScaledResolution): Boolean {
        val player = MinecraftWrapper.player ?: return false
        val effects = player.activePotionEffects
        if (effects == null || effects.isEmpty()) {
            setSize(0f, 0f)
            return false
        }
        if (!placed) {
            placeDefault(
                (sr.scaledWidth - 140f).coerceAtLeast(0f),
                (sr.scaledHeight - 60f).coerceAtLeast(0f),
                sr
            )
        }

        val fontRenderer = mc.fontRendererObj
        var yy = y
        var maxW = 0f
        for (effect in effects) {
            val potion = Potion.potionTypes[effect.potionID] ?: continue
            var pType: String = I18n.format(potion.name, arrayOfNulls<Any>(0))
            when (effect.amplifier) {
                1 -> pType = pType + EnumChatFormatting.DARK_AQUA + " II"
                2 -> pType = pType + EnumChatFormatting.BLUE + " III"
                3 -> pType = pType + EnumChatFormatting.DARK_PURPLE + " IV"
            }
            var d2 = ""
            if (effect.duration < 600 && effect.duration > 300) {
                d2 = EnumChatFormatting.YELLOW.toString() + Potion.getDurationString(effect)
            } else if (effect.duration < 300) {
                d2 = EnumChatFormatting.RED.toString() + Potion.getDurationString(effect)
            } else if (effect.duration > 600) {
                d2 = EnumChatFormatting.WHITE.toString() + Potion.getDurationString(effect)
            }
            val text = "$pType : $d2"
            fontRenderer.drawStringWithShadow(text, x, yy, ColorUtils.DARKMAGENTA.color)
            maxW = max(maxW, fontRenderer.getStringWidth(text).toFloat())
            yy += fontRenderer.FONT_HEIGHT + 2f
        }
        setSize(maxW, yy - y)
        return yy > y
    }
}
