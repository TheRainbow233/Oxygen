package org.oxygen.utils.render

import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import java.awt.Color
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object GuiRenderUtils {
    fun enableRender2D() {
        GL11.glEnable(3042)
        GL11.glDisable(2884)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glBlendFunc(770, 771)
        GL11.glLineWidth(1.0f)
    }

    fun disableRender2D() {
        GL11.glDisable(3042)
        GL11.glEnable(2884)
        GL11.glEnable(3553)
        GL11.glDisable(2848)
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f)
        GlStateManager.shadeModel(7424)
        GlStateManager.disableBlend()
        GlStateManager.enableTexture2D()
    }

    fun setColor(colorHex: Int) {
        val alpha = (colorHex shr 24 and 255).toFloat() / 255.0f
        val red = (colorHex shr 16 and 255).toFloat() / 255.0f
        val green = (colorHex shr 8 and 255).toFloat() / 255.0f
        val blue = (colorHex and 255).toFloat() / 255.0f
        GL11.glColor4f(red, green, blue, alpha)
    }

    fun drawRect(x: Float, y: Float, width: Float, height: Float, color: Color) {
        drawRect(x, y, width, height, color.rgb)
    }

    fun drawRect(x: Float, y: Float, width: Float, height: Float, color: Int) {
        enableRender2D()
        setColor(color)
        GL11.glBegin(7)
        GL11.glVertex2d(x.toDouble(), y.toDouble())
        GL11.glVertex2d((x + width).toDouble(), y.toDouble())
        GL11.glVertex2d((x + width).toDouble(), (y + height).toDouble())
        GL11.glVertex2d(x.toDouble(), (y + height).toDouble())
        GL11.glEnd()
        disableRender2D()
    }


    fun drawRoundedRect(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        edgeRadius: Float,
        color: Int,
        borderWidth: Float,
        borderColor: Int
    ) {
        var edgeRadius = edgeRadius
        var color = color
        var borderColor = borderColor
        if (color == 16777215) color = ColorUtils.WHITE.color
        if (borderColor == 16777215) borderColor = ColorUtils.WHITE.color

        if (edgeRadius < 0.0f) {
            edgeRadius = 0.0f
        }

        if (edgeRadius > width / 2.0f) {
            edgeRadius = width / 2.0f
        }

        if (edgeRadius > height / 2.0f) {
            edgeRadius = height / 2.0f
        }

        drawRect(x + edgeRadius, y + edgeRadius, width - edgeRadius * 2.0f, height - edgeRadius * 2.0f, color)
        drawRect(x + edgeRadius, y, width - edgeRadius * 2.0f, edgeRadius, color)
        drawRect(x + edgeRadius, y + height - edgeRadius, width - edgeRadius * 2.0f, edgeRadius, color)
        drawRect(x, y + edgeRadius, edgeRadius, height - edgeRadius * 2.0f, color)
        drawRect(x + width - edgeRadius, y + edgeRadius, edgeRadius, height - edgeRadius * 2.0f, color)
        enableRender2D()
        RenderUtil.color(color)
        GL11.glBegin(6)
        var centerX = x + edgeRadius
        var centerY = y + edgeRadius
        GL11.glVertex2d(centerX.toDouble(), centerY.toDouble())
        var vertices = min(max(edgeRadius, 10.0f), 90.0f).toInt()

        var i: Int
        var angleRadians: Double
        i = 0
        while (i < vertices + 1) {
            angleRadians = 6.283185307179586 * (i + 180).toDouble() / (vertices * 4).toDouble()
            GL11.glVertex2d(
                centerX.toDouble() + sin(angleRadians) * edgeRadius.toDouble(),
                centerY.toDouble() + cos(angleRadians) * edgeRadius.toDouble()
            )
            ++i
        }

        GL11.glEnd()
        GL11.glBegin(6)
        centerX = x + width - edgeRadius
        centerY = y + edgeRadius
        GL11.glVertex2d(centerX.toDouble(), centerY.toDouble())
        vertices = min(max(edgeRadius, 10.0f), 90.0f).toInt()

        i = 0
        while (i < vertices + 1) {
            angleRadians = 6.283185307179586 * (i + 90).toDouble() / (vertices * 4).toDouble()
            GL11.glVertex2d(
                centerX.toDouble() + sin(angleRadians) * edgeRadius.toDouble(),
                centerY.toDouble() + cos(angleRadians) * edgeRadius.toDouble()
            )
            ++i
        }

        GL11.glEnd()
        GL11.glBegin(6)
        centerX = x + edgeRadius
        centerY = y + height - edgeRadius
        GL11.glVertex2d(centerX.toDouble(), centerY.toDouble())
        vertices = min(max(edgeRadius, 10.0f), 90.0f).toInt()

        i = 0
        while (i < vertices + 1) {
            angleRadians = 6.283185307179586 * (i + 270).toDouble() / (vertices * 4).toDouble()
            GL11.glVertex2d(
                centerX.toDouble() + sin(angleRadians) * edgeRadius.toDouble(),
                centerY.toDouble() + cos(angleRadians) * edgeRadius.toDouble()
            )
            ++i
        }

        GL11.glEnd()
        GL11.glBegin(6)
        centerX = x + width - edgeRadius
        centerY = y + height - edgeRadius
        GL11.glVertex2d(centerX.toDouble(), centerY.toDouble())
        vertices = min(max(edgeRadius, 10.0f), 90.0f).toInt()

        i = 0
        while (i < vertices + 1) {
            angleRadians = 6.283185307179586 * i.toDouble() / (vertices * 4).toDouble()
            GL11.glVertex2d(
                centerX.toDouble() + sin(angleRadians) * edgeRadius.toDouble(),
                centerY.toDouble() + cos(angleRadians) * edgeRadius.toDouble()
            )
            ++i
        }

        GL11.glEnd()
        RenderUtil.color(borderColor)
        GL11.glLineWidth(borderWidth)
        GL11.glBegin(3)
        centerX = x + edgeRadius
        centerY = y + edgeRadius
        vertices = min(max(edgeRadius, 10.0f), 90.0f).toInt()

        i = vertices
        while (i >= 0) {
            angleRadians = 6.283185307179586 * (i + 180).toDouble() / (vertices * 4).toDouble()
            GL11.glVertex2d(
                centerX.toDouble() + sin(angleRadians) * edgeRadius.toDouble(),
                centerY.toDouble() + cos(angleRadians) * edgeRadius.toDouble()
            )
            --i
        }

        GL11.glVertex2d((x + edgeRadius).toDouble(), y.toDouble())
        GL11.glVertex2d((x + width - edgeRadius).toDouble(), y.toDouble())
        centerX = x + width - edgeRadius
        centerY = y + edgeRadius

        i = vertices
        while (i >= 0) {
            angleRadians = 6.283185307179586 * (i + 90).toDouble() / (vertices * 4).toDouble()
            GL11.glVertex2d(
                centerX.toDouble() + sin(angleRadians) * edgeRadius.toDouble(),
                centerY.toDouble() + cos(angleRadians) * edgeRadius.toDouble()
            )
            --i
        }

        GL11.glVertex2d((x + width).toDouble(), (y + edgeRadius).toDouble())
        GL11.glVertex2d((x + width).toDouble(), (y + height - edgeRadius).toDouble())
        centerX = x + width - edgeRadius
        centerY = y + height - edgeRadius

        i = vertices
        while (i >= 0) {
            angleRadians = 6.283185307179586 * i.toDouble() / (vertices * 4).toDouble()
            GL11.glVertex2d(
                centerX.toDouble() + sin(angleRadians) * edgeRadius.toDouble(),
                centerY.toDouble() + cos(angleRadians) * edgeRadius.toDouble()
            )
            --i
        }

        GL11.glVertex2d((x + width - edgeRadius).toDouble(), (y + height).toDouble())
        GL11.glVertex2d((x + edgeRadius).toDouble(), (y + height).toDouble())
        centerX = x + edgeRadius
        centerY = y + height - edgeRadius

        i = vertices
        while (i >= 0) {
            angleRadians = 6.283185307179586 * (i + 270).toDouble() / (vertices * 4).toDouble()
            GL11.glVertex2d(
                centerX.toDouble() + sin(angleRadians) * edgeRadius.toDouble(),
                centerY.toDouble() + cos(angleRadians) * edgeRadius.toDouble()
            )
            --i
        }

        GL11.glVertex2d(x.toDouble(), (y + height - edgeRadius).toDouble())
        GL11.glVertex2d(x.toDouble(), (y + edgeRadius).toDouble())
        GL11.glEnd()
        disableRender2D()
    }
}
