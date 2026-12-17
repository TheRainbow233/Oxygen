package org.oxygen.utils.render

import org.oxygen.event.events.Render3DEvent
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.item.ItemArmor
import net.minecraft.item.ItemBow
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.MathHelper
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

object RenderUtil {
    private val mc: Minecraft = Minecraft.getMinecraft()

    fun color(color: Int) {
        val f = (color shr 24 and 255).toFloat() / 255.0f
        val f1 = (color shr 16 and 255).toFloat() / 255.0f
        val f2 = (color shr 8 and 255).toFloat() / 255.0f
        val f3 = (color and 255).toFloat() / 255.0f
        GL11.glColor4f(f1, f2, f3, f)
    }

    @JvmStatic
    fun reAlpha(color: Int, alpha: Float): Int {
        try {
            val c = Color(color)
            val r = (1f / 255) * c.red
            val g = (1f / 255) * c.green
            val b = (1f / 255) * c.blue
            return Color(r, g, b, alpha).rgb
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        return color
    }

    @JvmStatic
    fun renderImage(src: ResourceLocation, x: Int, y: Int, w: Int, h: Int) {
        GL11.glPushMatrix()
        Minecraft.getMinecraft().textureManager.bindTexture(src)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.blendFunc(770, 771)
        GL11.glColor4d(1.0, 1.0, 1.0, 1.0)
        GL11.glEnable(3042)
        GuiScreen.drawModalRectWithCustomSizedTexture(x, y, 0.0f, 0.0f, w, h, w.toFloat(), h.toFloat())
        GL11.glPopMatrix()
    }

    fun renderImage(src: String, x: Int, y: Int, w: Int, h: Int) {
        renderImage(ResourceLocation(src), x, y, w, h)
    }

    fun drawIcon(x: Float, y: Float, sizex: Int, sizey: Int, resourceLocation: ResourceLocation?) {
        GL11.glPushMatrix()
        Minecraft.getMinecraft().textureManager.bindTexture(resourceLocation)
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glEnable(2848)
        GlStateManager.enableRescaleNormal()
        GlStateManager.enableAlpha()
        GlStateManager.alphaFunc(516, 0.1f)
        GlStateManager.enableBlend()
        GlStateManager.blendFunc(770, 771)
        GL11.glTranslatef(x, y, 0.0f)
        drawScaledRect(0, 0, 0.0f, 0.0f, sizex, sizey, sizex, sizey, sizex.toFloat(), sizey.toFloat())
        GlStateManager.disableAlpha()
        GlStateManager.disableRescaleNormal()
        GlStateManager.disableLighting()
        GlStateManager.disableRescaleNormal()
        GL11.glDisable(2848)
        GlStateManager.disableBlend()
        GL11.glPopMatrix()
    }

    fun drawScaledRect(
        x: Int, y: Int, u: Float, v: Float, uWidth: Int, vHeight: Int, width: Int, height: Int,
        tileWidth: Float, tileHeight: Float
    ) {
        Gui.drawScaledCustomSizeModalRect(x, y, u, v, uWidth, vHeight, width, height, tileWidth, tileHeight)
    }

    fun drawRoundedRect(x: Float, y: Float, x2: Float, y2: Float, round: Float, color: Int) {
        var x = x
        var y = y
        var x2 = x2
        var y2 = y2
        x = (x.toDouble() + ((round / 2.0f).toDouble() + 0.5)).toFloat()
        y = (y.toDouble() + ((round / 2.0f).toDouble() + 0.5)).toFloat()
        x2 = (x2.toDouble() - ((round / 2.0f).toDouble() + 0.5)).toFloat()
        y2 = (y2.toDouble() - ((round / 2.0f).toDouble() + 0.5)).toFloat()
        drawRect(x.toDouble(), y.toDouble(), x2.toDouble(), y2.toDouble(), color)
        circle(x2 - round / 2.0f, y + round / 2.0f, round, color)
        circle(x + round / 2.0f, y2 - round / 2.0f, round, color)
        circle(x + round / 2.0f, y + round / 2.0f, round, color)
        circle(x2 - round / 2.0f, y2 - round / 2.0f, round, color)
        drawRect(
            (x - round / 2.0f - 0.5f).toDouble(),
            (y + round / 2.0f).toDouble(),
            x2.toDouble(),
            (y2 - round / 2.0f).toDouble(),
            color
        )
        drawRect(
            x.toDouble(),
            (y + round / 2.0f).toDouble(),
            (x2 + round / 2.0f + 0.5f).toDouble(),
            (y2 - round / 2.0f).toDouble(),
            color
        )
        drawRect(
            (x + round / 2.0f).toDouble(),
            (y - round / 2.0f - 0.5f).toDouble(),
            (x2 - round / 2.0f).toDouble(),
            (y2 - round / 2.0f).toDouble(),
            color
        )
        drawRect(
            (x + round / 2.0f).toDouble(),
            y.toDouble(),
            (x2 - round / 2.0f).toDouble(),
            (y2 + round / 2.0f + 0.5f).toDouble(),
            color
        )
    }

    fun circle(x: Float, y: Float, radius: Float, fill: Int) {
        arc(x, y, 0.0f, 360.0f, radius, fill)
    }

    fun circle(x: Float, y: Float, radius: Float, fill: Color) {
        arc(x, y, 0.0f, 360.0f, radius, fill)
    }

    fun arc(
        x: Float, y: Float, start: Float, end: Float, radius: Float,
        color: Int
    ) {
        arcEllipse(x, y, start, end, radius, radius, color)
    }

    fun arc(
        x: Float, y: Float, start: Float, end: Float, radius: Float,
        color: Color
    ) {
        arcEllipse(x, y, start, end, radius, radius, color)
    }

    fun arcEllipse(
        x: Float, y: Float, start: Float, end: Float, w: Float, h: Float,
        color: Int
    ) {
        var start = start
        var end = end
        GlStateManager.color(0.0f, 0.0f, 0.0f)
        GL11.glColor4f(0.0f, 0.0f, 0.0f, 0.0f)
        var temp = 0.0f
        if (start > end) {
            temp = end
            end = start
            start = temp
        }
        val var11 = (color shr 24 and 0xFF) / 255.0f
        val var12 = (color shr 16 and 0xFF) / 255.0f
        val var13 = (color shr 8 and 0xFF) / 255.0f
        val var14 = (color and 0xFF) / 255.0f
        val var15 = Tessellator.getInstance().worldRenderer
        GlStateManager.enableBlend()
        GlStateManager.disableTexture2D()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(var12, var13, var14, var11)
        if (var11 > 0.5f) {
            GL11.glEnable(2848)
            GL11.glLineWidth(2.0f)
            GL11.glBegin(3)
            var i = end
            while (i >= start) {
                val ldx = cos(i * Math.PI / 180.0).toFloat() * w * 1.001f
                val ldy = sin(i * Math.PI / 180.0).toFloat() * h * 1.001f
                GL11.glVertex2f(x + ldx, y + ldy)
                i -= 4.0f
            }
            GL11.glEnd()
            GL11.glDisable(2848)
        }
        GL11.glBegin(6)
        var i = end
        while (i >= start) {
            val ldx = cos(i * Math.PI / 180.0).toFloat() * w
            val ldy = sin(i * Math.PI / 180.0).toFloat() * h
            GL11.glVertex2f(x + ldx, y + ldy)
            i -= 4.0f
        }
        GL11.glEnd()
        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
    }

    fun arcEllipse(
        x: Float, y: Float, start: Float, end: Float, w: Float, h: Float,
        color: Color
    ) {
        var start = start
        var end = end
        GlStateManager.color(0.0f, 0.0f, 0.0f)
        GL11.glColor4f(0.0f, 0.0f, 0.0f, 0.0f)
        var temp = 0.0f
        if (start > end) {
            temp = end
            end = start
            start = temp
        }
        GlStateManager.enableBlend()
        GlStateManager.disableTexture2D()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(
            color.red / 255.0f, color.green / 255.0f, color.blue / 255.0f,
            color.alpha / 255.0f
        )
        if (color.alpha > 0.5f) {
            GL11.glEnable(2848)
            GL11.glLineWidth(2.0f)
            GL11.glBegin(3)
            var i = end
            while (i >= start) {
                val ldx = cos(i * Math.PI / 180.0).toFloat() * w * 1.001f
                val ldy = sin(i * Math.PI / 180.0).toFloat() * h * 1.001f
                GL11.glVertex2f(x + ldx, y + ldy)
                i -= 4.0f
            }
            GL11.glEnd()
            GL11.glDisable(2848)
        }
        GL11.glBegin(6)
        var i = end
        while (i >= start) {
            val ldx = cos(i * Math.PI / 180.0).toFloat() * w
            val ldy = sin(i * Math.PI / 180.0).toFloat() * h
            GL11.glVertex2f(x + ldx, y + ldy)
            i -= 4.0f
        }
        GL11.glEnd()
        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
    }

    @JvmStatic
    fun drawRect(x: Double, y: Double, x1: Double, y2: Double, color: Int) {
        var x = x
        var y = y
        var x1 = x1
        var y2 = y2
        if (x < x1) {
            val i = x.toInt()
            x = x1
            x1 = i.toDouble()
        }

        if (y < y2) {
            val j = y.toInt()
            y = y2
            y2 = j.toDouble()
        }

        val f3 = (color shr 24 and 255).toFloat() / 255.0f
        val f = (color shr 16 and 255).toFloat() / 255.0f
        val f1 = (color shr 8 and 255).toFloat() / 255.0f
        val f2 = (color and 255).toFloat() / 255.0f
        val tessellator = Tessellator.getInstance()
        val worldrenderer = tessellator.worldRenderer
        GlStateManager.enableBlend()
        GlStateManager.disableTexture2D()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(f, f1, f2, f3)
        worldrenderer.begin(7, DefaultVertexFormats.POSITION)
        worldrenderer.pos(x, y2, 0.0).endVertex()
        worldrenderer.pos(x1, y2, 0.0).endVertex()
        worldrenderer.pos(x1, y, 0.0).endVertex()
        worldrenderer.pos(x, y, 0.0).endVertex()
        tessellator.draw()
        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
    }

    fun drawImage(image: ResourceLocation?, x: Int, y: Int, width: Int, height: Int, color: Color) {
        val scaledResolution = ScaledResolution(Minecraft.getMinecraft())
        GL11.glDisable(2929)
        GL11.glEnable(3042)
        GL11.glDepthMask(false)
        OpenGlHelper.glBlendFunc(770, 771, 1, 0)
        GL11.glColor4f(
            color.red.toFloat() / 255.0f,
            color.blue.toFloat() / 255.0f,
            color.red.toFloat() / 255.0f,
            1.0f
        )
        Minecraft.getMinecraft().textureManager.bindTexture(image)
        Gui.drawModalRectWithCustomSizedTexture(x, y, 0.0f, 0.0f, width, height, width.toFloat(), height.toFloat())
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glEnable(2929)
    }

    fun getAnimationState(animation: Double, finalState: Double, speed: Double): Double {
        var animation = animation
        val add = (0.01 * speed).toFloat()
        if (animation < finalState) {
            if (animation + add < finalState) animation += add.toDouble()
            else animation = finalState
        } else {
            if (animation - add > finalState) animation -= add.toDouble()
            else animation = finalState
        }
        return animation
    }

    fun drawGradientSideways(left: Double, top: Double, right: Double, bottom: Double, col1: Int, col2: Int) {
        val f = (col1 shr 24 and 0xFF) / 255.0f
        val f1 = (col1 shr 16 and 0xFF) / 255.0f
        val f2 = (col1 shr 8 and 0xFF) / 255.0f
        val f3 = (col1 and 0xFF) / 255.0f

        val f4 = (col2 shr 24 and 0xFF) / 255.0f
        val f5 = (col2 shr 16 and 0xFF) / 255.0f
        val f6 = (col2 shr 8 and 0xFF) / 255.0f
        val f7 = (col2 and 0xFF) / 255.0f
        GL11.glEnable(3042)
        GL11.glDisable(3553)
        GL11.glBlendFunc(770, 771)
        GL11.glEnable(2848)
        GL11.glShadeModel(7425)

        GL11.glPushMatrix()
        GL11.glBegin(7)
        GL11.glColor4f(f1, f2, f3, f)
        GL11.glVertex2d(left, top)
        GL11.glVertex2d(left, bottom)

        GL11.glColor4f(f5, f6, f7, f4)
        GL11.glVertex2d(right, bottom)
        GL11.glVertex2d(right, top)
        GL11.glEnd()
        GL11.glPopMatrix()

        GL11.glEnable(3553)
        GL11.glDisable(3042)
        GL11.glDisable(2848)
        GL11.glShadeModel(7424)
        GL11.glColor4d(255.0, 255.0, 255.0, 255.0)
    }

    fun drawLine(x: Float, y: Float, x2: Float, y2: Float, color: Color) {
        val tessellator = Tessellator.getInstance()
        val bufferBuilder = tessellator.worldRenderer
        GlStateManager.enableBlend()
        GlStateManager.disableTexture2D()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GL11.glEnable(2848)
        GL11.glLineWidth(1.0f)
        GlStateManager.color(
            color.red / 255.0f, color.green / 255.0f, color.blue / 255.0f,
            color.alpha / 255.0f
        )
        bufferBuilder.begin(1, DefaultVertexFormats.POSITION)
        bufferBuilder.pos(x.toDouble(), y.toDouble(), 0.0).endVertex()
        bufferBuilder.pos(x2.toDouble(), y2.toDouble(), 0.0).endVertex()
        tessellator.draw()
        GL11.glDisable(2848)
        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
    }

    fun drawLine(x: Double, y: Double, x2: Double, y2: Double, width: Int, color: Int) {
        val alpha = (color shr 24 and 255).toFloat() / 255.0f
        val red = (color shr 16 and 255).toFloat() / 255.0f
        val green = (color shr 8 and 255).toFloat() / 255.0f
        val blue = (color and 255).toFloat() / 255.0f
        GL11.glDisable(GL11.GL_TEXTURE_2D)
        GL11.glLineWidth(width.toFloat())
        GL11.glColor4f(red, green, blue, alpha)
        GL11.glBegin(GL11.GL_LINES)
        GL11.glVertex2d(x, y)
        GL11.glVertex2d(x2, y2)
        GL11.glEnd()
        GL11.glEnable(GL11.GL_TEXTURE_2D)
    }

    fun drawCircle(xx: Int, yy: Int, radius: Int, col: Color) {
        val sections = 70
        val dAngle = 6.283185307179586 / sections

        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glDisable(3553)
        GL11.glBlendFunc(770, 771)
        GL11.glEnable(2848)
        GL11.glShadeModel(7425)
        GL11.glBegin(2)
        for (i in 0 until sections) {
            val x = (radius * cos(i * dAngle)).toFloat()
            val y = (radius * sin(i * dAngle)).toFloat()

            GL11.glColor4f(
                col.red / 255.0f,
                col.green / 255.0f,
                col.blue / 255.0f,
                col.alpha / 255.0f
            )
            GL11.glVertex2f(xx + x, yy + y)
        }
        GlStateManager.color(0.0f, 0.0f, 0.0f)
        GL11.glEnd()
        GL11.glEnable(3553)
        GL11.glDisable(3042)
        GL11.glDisable(2848)
        GL11.glPopMatrix()
    }

    fun drawCircle(x: Float, y: Float, radius: Float, color: Int) {
        GL11.glDisable(GL11.GL_TEXTURE_2D)
        GL11.glEnable(GL11.GL_BLEND)
        GL11.glEnable(GL11.GL_POLYGON_SMOOTH)
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
        color(color)
        GL11.glBegin(GL11.GL_POLYGON)
        for (i in 0..360) {
            val x2 = sin(((i * Math.PI) / 180)) * radius
            val y2 = cos(((i * Math.PI) / 180)) * radius
            GL11.glVertex3d(x + x2, y + y2, 0.0)
        }
        GL11.glEnd()
        GL11.glDisable(GL11.GL_POLYGON_SMOOTH)
        GL11.glEnable(GL11.GL_TEXTURE_2D)
        GL11.glDisable(GL11.GL_BLEND)
    }

    fun drawOutRoundRectLine(
        left: Double,
        top: Double,
        right: Double,
        bottom: Double,
        raiius: Int,
        linewidth: Float,
        color: Int
    ) {
        val alpha = (color shr 24 and 255).toFloat() / 255.0f
        val red = (color shr 16 and 255).toFloat() / 255.0f
        val green = (color shr 8 and 255).toFloat() / 255.0f
        val blue = (color and 255).toFloat() / 255.0f
        GlStateManager.enableBlend()
        GL11.glDisable(GL11.GL_TEXTURE_2D)
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GL11.glEnable(GL11.GL_LINE_SMOOTH)
        GL11.glLineWidth(linewidth)
        GL11.glBegin(GL11.GL_LINE_LOOP)
        GL11.glColor4f(red, green, blue, alpha)
        for (`var` in 0..90) {
            val x = left - raiius * cos(`var` / 180.0 * Math.PI)
            val y = top - raiius * sin(`var` / 180.0 * Math.PI)
            GL11.glVertex2d(x, y)
        }
        for (`var` in 90 downTo 0) {
            val x = right + raiius * cos(`var` / 180.0 * Math.PI)
            val y = top - raiius * sin(`var` / 180.0 * Math.PI)
            GL11.glVertex2d(x, y)
        }
        for (`var` in 0..90) {
            val x = right + raiius * cos(`var` / 180.0 * Math.PI)
            val y = bottom + raiius * sin(`var` / 180.0 * Math.PI)
            GL11.glVertex2d(x, y)
        }
        for (`var` in 90 downTo 0) {
            val x = left - raiius * cos(`var` / 180.0 * Math.PI)
            val y = bottom + raiius * sin(`var` / 180.0 * Math.PI)
            GL11.glVertex2d(x, y)
        }
        GL11.glEnd()
        GL11.glEnable(GL11.GL_TEXTURE_2D)
        GL11.glColor4f(1f, 1f, 1f, 1f)
        GlStateManager.disableBlend()
    }

    fun doGlScissor(x: Float, y: Float, width: Float, height: Float) {
        val scaleFactor = ScaledResolution(mc).getScaleFactor()
        val left = MathHelper.floor_float(x * scaleFactor)
        val right = MathHelper.ceiling_float_int((x + width) * scaleFactor)
        val top = mc.displayHeight - MathHelper.ceiling_float_int((y + height) * scaleFactor)
        val bottom = mc.displayHeight - MathHelper.floor_float(y * scaleFactor)
        GL11.glScissor(left, top, max(0, right - left), max(0, bottom - top))
    }

    fun drawHLine(x: Double, y: Double, x1: Double, y1: Double, width: Float, color: Int) {
        val var11 = (color shr 24 and 0xFF) / 255.0f
        val var6 = (color shr 16 and 0xFF) / 255.0f
        val var7 = (color shr 8 and 0xFF) / 255.0f
        val var8 = (color and 0xFF) / 255.0f
        GlStateManager.enableBlend()
        GlStateManager.disableTexture2D()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(var6, var7, var8, var11)
        GL11.glPushMatrix()
        GL11.glLineWidth(width)
        GL11.glBegin(3)
        GL11.glVertex2d(x, y)
        GL11.glVertex2d(x1, y1)
        GL11.glEnd()
        GL11.glLineWidth(1.0f)
        GL11.glPopMatrix()
        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    fun whatTheFuckOpenGLThisFixesItemGlint() {
        GlStateManager.disableLighting()
        GlStateManager.disableDepth()
        GlStateManager.disableBlend()
        GlStateManager.enableLighting()
        GlStateManager.enableDepth()
        GlStateManager.disableLighting()
        GlStateManager.disableDepth()
        GlStateManager.disableTexture2D()
        GlStateManager.disableAlpha()
        GlStateManager.disableBlend()
        GlStateManager.enableBlend()
        GlStateManager.enableAlpha()
        GlStateManager.enableTexture2D()
        GlStateManager.enableLighting()
        GlStateManager.enableDepth()
    }

    fun renderItemStack(stack: ItemStack, x: Int, y: Int) {
        GL11.glPushMatrix()
        GL11.glDepthMask(true)
        GlStateManager.clear(256)
        RenderHelper.enableStandardItemLighting()
        mc.renderItem.zLevel = -150.0f
        whatTheFuckOpenGLThisFixesItemGlint()
        mc.renderItem.renderItemAndEffectIntoGUI(stack, x, y)
        mc.renderItem.renderItemOverlays(mc.fontRendererObj, stack, x, y)
        mc.renderItem.zLevel = 0.0f
        RenderHelper.disableStandardItemLighting()
        GlStateManager.disableCull()
        GlStateManager.enableAlpha()
        GlStateManager.disableBlend()
        GlStateManager.disableLighting()
        GlStateManager.scale(0.5, 0.5, 0.5)
        GlStateManager.disableDepth()
        renderEnchantText(stack, x, y)
        GlStateManager.enableDepth()
        GlStateManager.scale(2.0f, 2.0f, 2.0f)
        GL11.glPopMatrix()
    }

    fun renderEnchantText(stack: ItemStack, x: Int, y: Int) {
        var encY = y - 24
        var sLevel: Int
        var kLevel: Int
        var fLevel: Int
        if (stack.item is ItemArmor) {
            sLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack)
            kLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.thorns.effectId, stack)
            fLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack)
            if (sLevel > 0) {
                mc.fontRendererObj.drawString("p$sLevel", (x * 2), encY, 16777215)
                encY += 7
            }

            if (kLevel > 0) {
                mc.fontRendererObj.drawString("t$kLevel", (x * 2), encY, 16777215)
                encY += 7
            }

            if (fLevel > 0) {
                mc.fontRendererObj.drawString("u$fLevel", (x * 2), encY, 16777215)
                encY += 7
            }
        }

        var uLevel: Int
        if (stack.item is ItemBow) {
            sLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.power.effectId, stack)
            kLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.punch.effectId, stack)
            fLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.flame.effectId, stack)
            uLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack)
            if (sLevel > 0) {
                mc.fontRendererObj.drawString("d$sLevel", (x * 2), encY, 16777215)
                encY += 7
            }

            if (kLevel > 0) {
                mc.fontRendererObj.drawString("k$kLevel", (x * 2), encY, 16777215)
                encY += 7
            }

            if (fLevel > 0) {
                mc.fontRendererObj.drawString("f$fLevel", (x * 2), encY, 16777215)
                encY += 7
            }

            if (uLevel > 0) {
                mc.fontRendererObj.drawString("u$uLevel", (x * 2), encY, 16777215)
                encY += 7
            }
        }

        if (stack.item is ItemSword) {
            sLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack)
            kLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, stack)
            fLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack)
            uLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack)
            if (sLevel > 0) {
                mc.fontRendererObj.drawString("s$sLevel", (x * 2), encY, 16777215)
                encY += 7
            }

            if (kLevel > 0) {
                mc.fontRendererObj.drawString("k$kLevel", (x * 2), encY, 16777215)
                encY += 7
            }

            if (fLevel > 0) {
                mc.fontRendererObj.drawString("f$fLevel", (x * 2), encY, 16777215)
                encY += 7
            }

            if (uLevel > 0) {
                mc.fontRendererObj.drawString("u$uLevel", (x * 2), encY, 16777215)
            }
        }
    }

    fun drawBorderedRect(x: Float, y: Float, x2: Float, y2: Float, l1: Float, col1: Int, col2: Int) {
        drawRect(x.toDouble(), y.toDouble(), x2.toDouble(), y2.toDouble(), col2)
        val f = (col1 shr 24 and 0xFF) / 255.0f
        val f2 = (col1 shr 16 and 0xFF) / 255.0f
        val f3 = (col1 shr 8 and 0xFF) / 255.0f
        val f4 = (col1 and 0xFF) / 255.0f
        GL11.glEnable(3042)
        GL11.glDisable(3553)
        GL11.glBlendFunc(770, 771)
        GL11.glEnable(2848)
        GL11.glPushMatrix()
        GL11.glColor4f(f2, f3, f4, f)
        GL11.glLineWidth(l1)
        GL11.glBegin(1)
        GL11.glVertex2d(x.toDouble(), y.toDouble())
        GL11.glVertex2d(x.toDouble(), y2.toDouble())
        GL11.glVertex2d(x2.toDouble(), y2.toDouble())
        GL11.glVertex2d(x2.toDouble(), y.toDouble())
        GL11.glVertex2d(x.toDouble(), y.toDouble())
        GL11.glVertex2d(x2.toDouble(), y.toDouble())
        GL11.glVertex2d(x.toDouble(), y2.toDouble())
        GL11.glVertex2d(x2.toDouble(), y2.toDouble())
        GL11.glEnd()
        GL11.glPopMatrix()
        GL11.glEnable(3553)
        GL11.glDisable(3042)
        GL11.glDisable(2848)
    }

    fun drawBoundingBox(aa: AxisAlignedBB) {
        val tessellator = Tessellator.getInstance()
        val worldRenderer = tessellator.worldRenderer
        worldRenderer.begin(7, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.maxZ).endVertex()
        tessellator.draw()
        worldRenderer.begin(7, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.maxX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.maxZ).endVertex()
        tessellator.draw()
        worldRenderer.begin(7, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.minZ).endVertex()
        tessellator.draw()
        worldRenderer.begin(7, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.minZ).endVertex()
        tessellator.draw()
        worldRenderer.begin(7, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.minZ).endVertex()
        tessellator.draw()
        worldRenderer.begin(7, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.minX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.maxZ).endVertex()
        tessellator.draw()
    }

    @JvmStatic
    fun drawOutlinedBoundingBox(aa: AxisAlignedBB) {
        val tessellator = Tessellator.getInstance()
        val worldRenderer = tessellator.worldRenderer
        worldRenderer.begin(3, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        tessellator.draw()
        worldRenderer.begin(3, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        tessellator.draw()
        worldRenderer.begin(1, DefaultVertexFormats.POSITION)
        worldRenderer.pos(aa.minX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.minZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.maxX, aa.maxY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.minY, aa.maxZ).endVertex()
        worldRenderer.pos(aa.minX, aa.maxY, aa.maxZ).endVertex()
        tessellator.draw()
    }

    fun pre3D() {
        GL11.glPushMatrix()
        GL11.glEnable(GL11.GL_BLEND)
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GL11.glShadeModel(GL11.GL_SMOOTH)
        GL11.glDisable(GL11.GL_TEXTURE_2D)
        GL11.glEnable(GL11.GL_LINE_SMOOTH)
        GL11.glDisable(GL11.GL_DEPTH_TEST)
        GL11.glDisable(GL11.GL_LIGHTING)
        GL11.glDepthMask(false)
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST)
    }

    fun post3D() {
        GL11.glDepthMask(true)
        GL11.glEnable(GL11.GL_DEPTH_TEST)
        GL11.glDisable(GL11.GL_LINE_SMOOTH)
        GL11.glEnable(GL11.GL_TEXTURE_2D)
        GL11.glDisable(GL11.GL_BLEND)
        GL11.glPopMatrix()
        GL11.glColor4f(1f, 1f, 1f, 1f)
    }

    fun entityESPBox(e: Entity, color: Color, event: Render3DEvent) {
        val posX = e.lastTickPosX + (e.posX - e.lastTickPosX) * event.partialTicks.toDouble() - Minecraft.getMinecraft()
            .getRenderManager().viewerPosX
        val posY = e.lastTickPosY + (e.posY - e.lastTickPosY) * event.partialTicks.toDouble() - Minecraft.getMinecraft()
            .getRenderManager().viewerPosY
        val posZ = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * event.partialTicks.toDouble() - Minecraft.getMinecraft()
            .getRenderManager().viewerPosZ
        var box = AxisAlignedBB.fromBounds(
            posX - e.width.toDouble(),
            posY,
            posZ - e.width.toDouble(),
            posX + e.width.toDouble(),
            posY + e.height.toDouble() + 0.2,
            posZ + e.width.toDouble()
        )
        if (e is EntityLivingBase) {
            box = AxisAlignedBB.fromBounds(
                posX - e.width.toDouble() + 0.2,
                posY,
                posZ - e.width.toDouble() + 0.2,
                posX + e.width.toDouble() - 0.2,
                posY + e.height.toDouble() + (if (e.isSneaking()) 0.02 else 0.2),
                posZ + e.width.toDouble() - 0.2
            )
        }
        GL11.glLineWidth(1.0f)
        GL11.glColor4f(
            color.getRed().toFloat() / 255.0f,
            color.getGreen().toFloat() / 255.0f,
            color.getBlue().toFloat() / 255.0f,
            1f
        )
        drawOutlinedBoundingBox(box)
    }

    @JvmStatic
    fun drawFastRoundedRect(x0: Int, y0: Float, x1: Int, y1: Float, radius: Float, color: Int) {
        val Semicircle = 18
        val f = 90.0f / Semicircle
        val f2 = (color shr 24 and 0xFF) / 255.0f
        val f3 = (color shr 16 and 0xFF) / 255.0f
        val f4 = (color shr 8 and 0xFF) / 255.0f
        val f5 = (color and 0xFF) / 255.0f
        GL11.glDisable(2884)
        GL11.glDisable(3553)
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        OpenGlHelper.glBlendFunc(770, 771, 1, 0)
        GL11.glColor4f(f3, f4, f5, f2)
        GL11.glBegin(5)
        GL11.glVertex2f(x0 + radius, y0)
        GL11.glVertex2f(x0 + radius, y1)
        GL11.glVertex2f(x1 - radius, y0)
        GL11.glVertex2f(x1 - radius, y1)
        GL11.glEnd()
        GL11.glBegin(5)
        GL11.glVertex2f(x0.toFloat(), y0 + radius)
        GL11.glVertex2f(x0 + radius, y0 + radius)
        GL11.glVertex2f(x0.toFloat(), y1 - radius)
        GL11.glVertex2f(x0 + radius, y1 - radius)
        GL11.glEnd()
        GL11.glBegin(5)
        GL11.glVertex2f(x1.toFloat(), y0 + radius)
        GL11.glVertex2f(x1 - radius, y0 + radius)
        GL11.glVertex2f(x1.toFloat(), y1 - radius)
        GL11.glVertex2f(x1 - radius, y1 - radius)
        GL11.glEnd()
        GL11.glBegin(6)
        var f6 = x1 - radius
        var f7 = y0 + radius
        GL11.glVertex2f(f6, f7)
        var j = 0
        j = 0
        while (j <= Semicircle) {
            val f8 = j * f
            GL11.glVertex2f(
                (f6 + radius * cos(Math.toRadians(f8.toDouble()))).toFloat(),
                (f7 - radius * sin(Math.toRadians(f8.toDouble()))).toFloat()
            )
            ++j
        }
        GL11.glEnd()
        GL11.glBegin(6)
        f6 = x0 + radius
        f7 = y0 + radius
        GL11.glVertex2f(f6, f7)
        j = 0
        while (j <= Semicircle) {
            val f9 = j * f
            GL11.glVertex2f(
                (f6 - radius * cos(Math.toRadians(f9.toDouble()))).toFloat(),
                (f7 - radius * sin(Math.toRadians(f9.toDouble()))).toFloat()
            )
            ++j
        }
        GL11.glEnd()
        GL11.glBegin(6)
        f6 = x0 + radius
        f7 = y1 - radius
        GL11.glVertex2f(f6, f7)
        j = 0
        while (j <= Semicircle) {
            val f10 = j * f
            GL11.glVertex2f(
                (f6 - radius * cos(Math.toRadians(f10.toDouble()))).toFloat(),
                (f7 + radius * sin(Math.toRadians(f10.toDouble()))).toFloat()
            )
            ++j
        }
        GL11.glEnd()
        GL11.glBegin(6)
        f6 = x1 - radius
        f7 = y1 - radius
        GL11.glVertex2f(f6, f7)
        j = 0
        while (j <= Semicircle) {
            val f11 = j * f
            GL11.glVertex2f(
                (f6 + radius * cos(Math.toRadians(f11.toDouble()))).toFloat(),
                (f7 + radius * sin(Math.toRadians(f11.toDouble()))).toFloat()
            )
            ++j
        }
        GL11.glEnd()
        GL11.glEnable(3553)
        GL11.glEnable(2884)
        GL11.glDisable(3042)
        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
    }

    @JvmOverloads
    fun drawImage(resourceLocation: ResourceLocation, n: Int, n2: Int, n3: Int, n4: Int, n5: Float = 1.0f) {
        val scaledResolution = ScaledResolution(Minecraft.getMinecraft())
        GL11.glDisable(2929)
        GL11.glEnable(3042)
        GL11.glDepthMask(false)
        OpenGlHelper.glBlendFunc(770, 771, 1, 0)
        GL11.glColor4f(1.0f, 1.0f, 1.0f, n5)
        Minecraft.getMinecraft().textureManager.bindTexture(resourceLocation)
        Gui.drawModalRectWithCustomSizedTexture(n, n2, 0.0f, 0.0f, n3, n4, n3.toFloat(), n4.toFloat())
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glEnable(2929)
    }

    fun startDrawing() {
        GL11.glEnable(3042)
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glEnable(2848)
        GL11.glDisable(3553)
        GL11.glDisable(2929)
        Minecraft.getMinecraft().entityRenderer.setupCameraTransform(
            Minecraft.getMinecraft().timer.renderPartialTicks,
            0
        )
    }

    fun stopDrawing() {
        GL11.glDisable(3042)
        GL11.glEnable(3553)
        GL11.glDisable(2848)
        GL11.glDisable(3042)
        GL11.glEnable(2929)
    }

    fun rainbow(delay: Int): Int {
        var rainbow = ceil((System.currentTimeMillis() + delay.toLong()).toDouble() / 10.0)
        return Color.getHSBColor(((360.0.also { rainbow %= it }) / 360.0).toFloat(), 0.5f, 1.0f).rgb
    }

    fun drawHLine(x: Float, y: Float, x1: Float, y1: Int) {
        var x = x
        var y = y
        if (y < x) {
            val var5 = x
            x = y
            y = var5
        }
        drawRect(x.toDouble(), x1.toDouble(), (y + 1.0f).toDouble(), (x1 + 1.0f).toDouble(), y1)
    }

    fun drawVLine(x: Float, y: Float, x1: Float, y1: Int) {
        var y = y
        var x1 = x1
        if (x1 < y) {
            val var5 = y
            y = x1
            x1 = var5
        }
        drawRect(x.toDouble(), (y + 1.0f).toDouble(), (x + 1.0f).toDouble(), x1.toDouble(), y1)
    }

    fun enableGL2D() {
        GL11.glDisable(GL11.GL_DEPTH_TEST)
        GL11.glEnable(GL11.GL_BLEND)
        GL11.glDisable(GL11.GL_TEXTURE_2D)
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
        GL11.glDepthMask(true)
        GL11.glEnable(GL11.GL_LINE_SMOOTH)
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST)
        GL11.glHint(GL11.GL_POLYGON_SMOOTH_HINT, GL11.GL_NICEST)
    }

    fun disableGL2D() {
        GL11.glEnable(GL11.GL_TEXTURE_2D)
        GL11.glDisable(GL11.GL_BLEND)
        GL11.glEnable(GL11.GL_DEPTH_TEST)
        GL11.glDisable(GL11.GL_LINE_SMOOTH)
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_DONT_CARE)
        GL11.glHint(GL11.GL_POLYGON_SMOOTH_HINT, GL11.GL_DONT_CARE)
    }

    fun drawRoundedRect2(var0: Float, var1: Float, var2: Float, var3: Float, var4: Int, var5: Int) {
        var var0 = var0
        var var1 = var1
        var var2 = var2
        var var3 = var3
        enableGL2D()
        GL11.glScalef(0.5f, 0.5f, 0.5f)
        drawVLine(
            2.0f.let { var0 *= it; var0 },
            (2.0f.let { var1 *= it; var1 }) + 1.0f,
            (2.0f.let { var3 *= it; var3 }) - 2.0f,
            var4
        )
        drawVLine((2.0f.let { var2 *= it; var2 }) - 1.0f, var1 + 1.0f, var3 - 2.0f, var4)
        drawHLine(var0 + 2.0f, var2 - 3.0f, var1, var4)
        drawHLine(var0 + 2.0f, var2 - 3.0f, var3 - 1.0f, var4)
        drawHLine(var0 + 1.0f, var0 + 1.0f, var1 + 1.0f, var4)
        drawHLine(var2 - 2.0f, var2 - 2.0f, var1 + 1.0f, var4)
        drawHLine(var2 - 2.0f, var2 - 2.0f, var3 - 2.0f, var4)
        drawHLine(var0 + 1.0f, var0 + 1.0f, var3 - 2.0f, var4)
        drawRect(
            (var0 + 1.0f).toDouble(),
            (var1 + 1.0f).toDouble(),
            (var2 - 1.0f).toDouble(),
            (var3 - 1.0f).toDouble(),
            var5
        )
        GL11.glScalef(2.0f, 2.0f, 2.0f)
        disableGL2D()
    }

    fun drawEntityESP(
        x: Double, y: Double, z: Double, width: Double, height: Double, red: Float,
        green: Float, blue: Float, alpha: Float
    ) {
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glLineWidth(1.0f)
        GL11.glColor4f(red, green, blue, 1.0f)
        drawOutlinedBoundingBox(AxisAlignedBB(x - width, y, z - width, x + width, y + height, z + width))
        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x - width, y, z - width, x + width, y + height, z + width))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawEntityESP(
        x: Double, y: Double, z: Double, x1: Double, y1: Double, z1: Double, red: Float,
        green: Float, blue: Float, alpha: Float
    ) {
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glLineWidth(1.0f)
        GL11.glColor4f(red, green, blue, 1.0f)
        drawOutlinedBoundingBox(AxisAlignedBB(x, y, z, x1, y1, z1))
        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x, y, z, x1, y1, z1))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }
}
