package org.oxygen.utils.render

import org.oxygen.utils.render.OutlineRenderer.applyColor
import org.oxygen.utils.render.OutlineRenderer.begin
import org.oxygen.utils.render.OutlineRenderer.colorStencilPass
import org.oxygen.utils.render.OutlineRenderer.end
import org.oxygen.utils.render.OutlineRenderer.fillPass
import org.oxygen.utils.render.OutlineRenderer.linePass
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.shader.Framebuffer
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.init.Items
import net.minecraft.item.*
import net.minecraft.scoreboard.ScorePlayerTeam
import net.minecraft.util.AxisAlignedBB
import org.lwjgl.opengl.EXTFramebufferObject
import org.lwjgl.opengl.GL11
import org.lwjgl.util.glu.Cylinder
import java.awt.Color
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object WorldRenderUtils {
    var mc: Minecraft = Minecraft.getMinecraft()

    val scaledHeight: Int
        get() {
            val scaledResolution = ScaledResolution(mc)
            return scaledResolution.scaledHeight
        }

    val scaledWidth: Int
        get() {
            val scaledResolution = ScaledResolution(mc)
            return scaledResolution.scaledWidth
        }

    @Deprecated(
        """已收敛进 {@link OutlineRenderer}，这里只保留成兼容委托。
      新代码请用 {@code OutlineRenderer.outline(color, lineWidth, body)}，
      或分步调用 {@code begin / linePass / fillPass / colorPass / end}。"""
    )
    fun renderOne() {
        begin(3.0f)
        linePass()
    }

    fun checkSetupFBO() {
        val fbo = mc.framebuffer
        if (fbo != null && fbo.depthBuffer > -1) {
            setupFBO(fbo)
            fbo.depthBuffer = -1
        }
    }

    fun setupFBO(fbo: Framebuffer) {
        EXTFramebufferObject.glDeleteRenderbuffersEXT(fbo.depthBuffer)
        val stencil_depth_buffer_ID = EXTFramebufferObject.glGenRenderbuffersEXT()
        EXTFramebufferObject.glBindRenderbufferEXT(36161, stencil_depth_buffer_ID)
        EXTFramebufferObject.glRenderbufferStorageEXT(
            36161, 34041, mc.displayWidth,
            mc.displayHeight
        )
        EXTFramebufferObject.glFramebufferRenderbufferEXT(36160, 36128, 36161, stencil_depth_buffer_ID)
        EXTFramebufferObject.glFramebufferRenderbufferEXT(36160, 36096, 36161, stencil_depth_buffer_ID)
    }

    @Deprecated("见 {@link #renderOne()}。 ")
    fun renderTwo() {
        fillPass()
    }

    @Deprecated("见 {@link #renderOne()}。 ")
    fun renderThree() {
        colorStencilPass()
    }

    val scaledResolution: ScaledResolution
        get() = ScaledResolution(mc)

    @Deprecated("见 {@link #renderOne()}。 ")
    fun renderFour(color: Int) {
        applyColor(color)
    }

    fun getTeamColor(player: Entity): Int {
        var var2 = 16777215

        if (player is EntityPlayer) {
            val var6 = player.team as ScorePlayerTeam?

            if (var6 != null) {
                val var7 = FontRenderer.getFormatFromString(var6.colorPrefix)

                if (var7.length >= 2) {
                    if (!"0123456789abcdef".contains(var7[1].toString())) return var2

                    var2 = mc.fontRendererObj.getColorCode(var7[1])
                }
            }
        }

        return var2
    }

    @Deprecated("见 {@link #renderOne()}。 ")
    fun renderFive() {
        end()
    }

    fun enableGL3D(lineWidth: Float) {
        GL11.glDisable(3008)
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glEnable(2884)

        GL11.glEnable(2848)
        GL11.glHint(3154, 4354)
        GL11.glHint(3155, 4354)
        GL11.glLineWidth(lineWidth)
    }

    fun disableGL3D() {
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDisable(3042)
        GL11.glEnable(3008)
        GL11.glDepthMask(true)
        GL11.glCullFace(1029)

        GL11.glDisable(2848)
        GL11.glHint(3154, 4352)
        GL11.glHint(3155, 4352)
    }

    @Deprecated("")
    fun drawRect(x: Float, y: Float, x1: Float, y1: Float, color: Int) {
        enableGL2D()
        glColor(color)
        drawRect(x, y, x1, y1)
        disableGL2D()
    }

    @Deprecated("")
    fun drawRect(x: Float, y: Float, x1: Float, y1: Float, r: Float, g: Float, b: Float, a: Float) {
        enableGL2D()
        GL11.glColor4f(r, g, b, a)
        drawRect(x, y, x1, y1)
        disableGL2D()
    }

    @Deprecated("")
    fun drawRect(x: Float, y: Float, x1: Float, y1: Float) {
        GL11.glBegin(7)
        GL11.glVertex2f(x, y1)
        GL11.glVertex2f(x1, y1)
        GL11.glVertex2f(x1, y)
        GL11.glVertex2f(x, y)
        GL11.glEnd()
    }

    fun drawBorderedRectReliant(
        x: Float, y: Float, x1: Float, y1: Float, lineWidth: Float, inside: Int,
        border: Int
    ) {
        enableGL2D()
        drawRect(x, y, x1, y1, inside)
        glColor(border)
        GL11.glEnable(3042)
        GL11.glDisable(3553)
        GL11.glBlendFunc(770, 771)
        GL11.glLineWidth(lineWidth)
        GL11.glBegin(3)
        GL11.glVertex2f(x, y)
        GL11.glVertex2f(x, y1)
        GL11.glVertex2f(x1, y1)
        GL11.glVertex2f(x1, y)
        GL11.glVertex2f(x, y)
        GL11.glEnd()
        GL11.glEnable(3553)
        GL11.glDisable(3042)
        disableGL2D()
    }

    @get:Deprecated("")
    val scaleFactor: Float
        get() {
            val scaledResolution = ScaledResolution(mc)
            return scaledResolution.scaleFactor.toFloat()
        }

    @get:Deprecated("")
    val displayWidth: Int
        get() {
            val scaledResolution = ScaledResolution(mc)
            return scaledResolution.scaledWidth
        }

    @get:Deprecated("")
    val displayHeight: Int
        get() {
            val scaledResolution = ScaledResolution(mc)
            return scaledResolution.scaledHeight
        }

    private fun renderEnchantText(stack: ItemStack, x: Int, y: Int) {
        var enchantmentY = y - 24
        if (stack.enchantmentTagList != null && stack.enchantmentTagList.tagCount() >= 6) {
            mc.fontRendererObj.drawStringWithShadow("god", (x * 2).toFloat(), enchantmentY.toFloat(), 16711680)
            return
        }
        if (stack.item is ItemArmor) {
            val protectionLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack)
            val projectileProtectionLevel = EnchantmentHelper
                .getEnchantmentLevel(Enchantment.projectileProtection.effectId, stack)
            val blastProtectionLevel = EnchantmentHelper.getEnchantmentLevel(
                Enchantment.blastProtection.effectId,
                stack
            )
            val fireProtectionLevel = EnchantmentHelper.getEnchantmentLevel(
                Enchantment.fireProtection.effectId,
                stack
            )
            val thornsLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.thorns.effectId, stack)
            val unbreakingLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack)
            if (protectionLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "pr$protectionLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (projectileProtectionLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "pp$projectileProtectionLevel", (x * 2).toFloat(), enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (blastProtectionLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "bp$blastProtectionLevel", (x * 2).toFloat(), enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (fireProtectionLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "fp$fireProtectionLevel", (x * 2).toFloat(), enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (thornsLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "t$thornsLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (unbreakingLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "u$unbreakingLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
        }
        if (stack.item is ItemBow) {
            val powerLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.power.effectId, stack)
            val punchLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.punch.effectId, stack)
            val flameLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.flame.effectId, stack)
            val unbreakingLevel2 = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack)
            if (powerLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "po$powerLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (punchLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "pu$punchLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (flameLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "f$flameLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (unbreakingLevel2 > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "u$unbreakingLevel2",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
        }
        if (stack.item is ItemSword) {
            val sharpnessLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack)
            val knockbackLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, stack)
            val fireAspectLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack)
            val unbreakingLevel2 = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack)
            if (sharpnessLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "sh$sharpnessLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (knockbackLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "kn$knockbackLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (fireAspectLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "f$fireAspectLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (unbreakingLevel2 > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "ub$unbreakingLevel2",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
            }
        }
        if (stack.getItem() is ItemTool) {
            val unbreakingLevel3 = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack)
            val efficiencyLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack)
            val fortuneLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.fortune.effectId, stack)
            val silkTouch = EnchantmentHelper.getEnchantmentLevel(Enchantment.silkTouch.effectId, stack)
            if (efficiencyLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "eff$efficiencyLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (fortuneLevel > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "fo$fortuneLevel",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (silkTouch > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "st$silkTouch",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
                enchantmentY += 8
            }
            if (unbreakingLevel3 > 0) {
                mc.fontRendererObj.drawStringWithShadow(
                    "ub$unbreakingLevel3",
                    (x * 2).toFloat(),
                    enchantmentY.toFloat(),
                    -1052689
                )
            }
        }
        if (stack.item === Items.golden_apple && stack.hasEffect()) {
            mc.fontRendererObj.drawStringWithShadow("god", (x * 2).toFloat(), enchantmentY.toFloat(), -1052689)
        }
    }

    fun enableGL2D() {
        GL11.glDisable(2929)
        GL11.glEnable(3042)
        GL11.glDisable(3553)
        GL11.glBlendFunc(770, 771)
        GL11.glDepthMask(true)
        GL11.glEnable(2848)
        GL11.glHint(3154, 4354)
        GL11.glHint(3155, 4354)
    }

    fun disableGL2D() {
        GL11.glEnable(3553)
        GL11.glDisable(3042)
        GL11.glEnable(2929)
        GL11.glDisable(2848)
        GL11.glHint(3154, 4352)
        GL11.glHint(3155, 4352)
    }

    fun glColor(color: Color) {
        GL11.glColor4f(
            color.red.toFloat() / 255.0f, color.green.toFloat() / 255.0f,
            color.blue.toFloat() / 255.0f, color.alpha.toFloat() / 255.0f
        )
    }

    fun glColor(hex: Int) {
        val alpha = (hex shr 24 and 255).toFloat() / 255.0f
        val red = (hex shr 16 and 255).toFloat() / 255.0f
        val green = (hex shr 8 and 255).toFloat() / 255.0f
        val blue = (hex and 255).toFloat() / 255.0f
        GL11.glColor4f(red, green, blue, alpha)
    }

    fun glColor(alpha: Float, redRGB: Int, greenRGB: Int, blueRGB: Int) {
        val red = 0.003921569f * redRGB.toFloat()
        val green = 0.003921569f * greenRGB.toFloat()
        val blue = 0.003921569f * blueRGB.toFloat()
        GL11.glColor4f(red, green, blue, alpha)
    }

    @Deprecated("")
    fun drawBorderRect(left: Int, top: Int, right: Int, bottom: Int, bcolor: Int, icolor: Int, bwidth: Int) {
        Gui.drawRect(left + bwidth, top + bwidth, right - bwidth, bottom - bwidth, icolor)
        Gui.drawRect(left, top + 1, left + bwidth, bottom - 1, bcolor)
        Gui.drawRect(left + bwidth, top, right, top + bwidth, bcolor)
        Gui.drawRect(left + bwidth, bottom - bwidth, right, bottom, bcolor)
        Gui.drawRect(right - bwidth, top + bwidth, right, bottom - bwidth, bcolor)
    }

    fun drawRectZZ(x: Double, y: Double, x1: Double, y1: Double) {
        GL11.glBegin(7)
        GL11.glVertex2f(x.toFloat(), y1.toFloat())
        GL11.glVertex2f(x1.toFloat(), y1.toFloat())
        GL11.glVertex2f(x1.toFloat(), y.toFloat())
        GL11.glVertex2f(x.toFloat(), y.toFloat())
        GL11.glEnd()
    }

    fun transparency(color: Int, alpha: Float): Int {
        val c = Color(color)
        val r = 0.003921569f * c.red
        val g = 0.003921569f * c.green
        val b = 0.003921569f * c.blue
        return Color(r, g, b, alpha).rgb
    }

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

    fun drawBlockESP(x: Double, y: Double, z: Double, maincoolor: Int, borderColor: Int, lineWidth: Float) {
        val alpha = (maincoolor shr 24 and 255).toFloat() / 255.0f
        val red = (maincoolor shr 16 and 255).toFloat() / 255.0f
        val green = (maincoolor shr 8 and 255).toFloat() / 255.0f
        val blue = (maincoolor and 255).toFloat() / 255.0f

        val lineAlpha = (borderColor shr 24 and 255).toFloat() / 255.0f
        val lineRed = (borderColor shr 16 and 255).toFloat() / 255.0f
        val lineGreen = (borderColor shr 8 and 255).toFloat() / 255.0f
        val lineBlue = (borderColor and 255).toFloat() / 255.0f

        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)

        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x, y, z, x + 1.0, y + 1.0, z + 1.0))
        GL11.glLineWidth(lineWidth)
        GL11.glColor4f(lineRed, lineGreen, lineBlue, lineAlpha)
        drawOutlinedBoundingBox(AxisAlignedBB(x, y, z, x + 1.0, y + 1.0, z + 1.0))

        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawPointESP(x: Double, y: Double, z: Double, maincoolor: Int) {
        val alpha = (maincoolor shr 24 and 255).toFloat() / 255.0f
        val red = (maincoolor shr 16 and 255).toFloat() / 255.0f
        val green = (maincoolor shr 8 and 255).toFloat() / 255.0f
        val blue = (maincoolor and 255).toFloat() / 255.0f

        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)

        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x, y, z, x + 0.1, y + 0.1, z + 0.1))

        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawFilledBBESP(axisalignedbb: AxisAlignedBB?, color: Int) {
        GL11.glPushMatrix()
        val red = (color shr 24 and 0xFF) / 255.0f
        val green = (color shr 16 and 0xFF) / 255.0f
        val blue = (color shr 8 and 0xFF) / 255.0f
        val alpha = (color and 0xFF) / 255.0f
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(2896)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glColor4f(red, green, blue, alpha)
        drawFilledBox(axisalignedbb)
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2896)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawFilledBox(boundingBox: AxisAlignedBB?) {
        if (boundingBox == null) {
            return
        }
        GL11.glBegin(7)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glEnd()
        GL11.glBegin(7)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        GL11.glEnd()
        GL11.glBegin(7)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        GL11.glEnd()
        GL11.glBegin(7)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        GL11.glEnd()
        GL11.glBegin(7)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        GL11.glEnd()
        GL11.glBegin(7)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        GL11.glEnd()
        GL11.glBegin(7)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        GL11.glVertex3d(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        GL11.glEnd()
    }

    fun drawBoundingBoxESP(axisalignedbb: AxisAlignedBB?, width: Float, color: Int) {
        GL11.glPushMatrix()
        val red = (color shr 24 and 0xFF) / 255.0f
        val green = (color shr 16 and 0xFF) / 255.0f
        val blue = (color shr 8 and 0xFF) / 255.0f
        val alpha = (color and 0xFF) / 255.0f
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(2896)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glLineWidth(width)
        GL11.glColor4f(red, green, blue, alpha)
        drawOutlinedBox(axisalignedbb)
        GL11.glLineWidth(1.0f)
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2896)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawBlockESP(
        x: Double, y: Double, z: Double, red: Float, green: Float, blue: Float, alpha: Float,
        lineRed: Float, lineGreen: Float, lineBlue: Float, lineAlpha: Float, lineWidth: Float
    ) {
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x, y, z, x + 1.0, y + 1.0, z + 1.0))
        GL11.glLineWidth(lineWidth)
        GL11.glColor4f(lineRed, lineGreen, lineBlue, lineAlpha)
        drawOutlinedBoundingBox(AxisAlignedBB(x, y, z, x + 1.0, y + 1.0, z + 1.0))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawClickTPESP(
        x: Double, y: Double, z: Double, red: Float, green: Float, blue: Float, alpha: Float,
        lineRed: Float, lineGreen: Float, lineBlue: Float, lineAlpha: Float, lineWidth: Float
    ) {
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x, y + 1.1, z, x + 1.0, y + 1.0, z + 1.0))
        GL11.glLineWidth(lineWidth)
        GL11.glColor4f(lineRed, lineGreen, lineBlue, lineAlpha)
        drawOutlinedBoundingBox(AxisAlignedBB(x, y + 1.1, z, x + 1.0, y + 1.0, z + 1.0))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawSolidBlockESP(
        x: Double, y: Double, z: Double, red: Float, green: Float, blue: Float,
        alpha: Float
    ) {
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x, y, z, x + 1.0, y + 1.0, z + 1.0))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawSolidBoxESP(x: Double, y: Double, z: Double, color: Color, size: Float) {
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glColor4f(color.getRed() / 255f, color.getGreen() / 255f, color.getBlue() / 255f, color.getAlpha() / 255f)
        drawBoundingBox(AxisAlignedBB(x, y, z, x + size, y + size, z + size))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawOutlinedEntityESP(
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
        GL11.glLineWidth(3f)
        GL11.glColor4f(red, green, blue, alpha)
        drawOutlinedBoundingBox(AxisAlignedBB(x - width, y, z - width, x + width, y + height, z + width))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun setColor(colorHex: Int) {
        val alpha = (colorHex shr 24 and 255).toFloat() / 255.0f
        val red = (colorHex shr 16 and 255).toFloat() / 255.0f
        val green = (colorHex shr 8 and 255).toFloat() / 255.0f
        val blue = (colorHex and 255).toFloat() / 255.0f
        GL11.glColor4f(red, green, blue, if (alpha == 0.0f) 1.0f else alpha)
    }

    fun drawSolidEntityESP(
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
        x: Double, y: Double, z: Double, width: Double, height: Double, red: Float, green: Float,
        blue: Float, alpha: Float, lineRed: Float, lineGreen: Float, lineBlue: Float, lineAlpha: Float, lineWdith: Float
    ) {
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)
        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x - width, y, z - width, x + width, y + height, z + width))
        GL11.glLineWidth(lineWdith)
        GL11.glColor4f(lineRed, lineGreen, lineBlue, lineAlpha)
        drawOutlinedBoundingBox(AxisAlignedBB(x - width, y, z - width, x + width, y + height, z + width))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawHat(
        x: Double, y: Double, z: Double, width: Double, height: Double, red: Float, green: Float,
        blue: Float, alpha: Float, lineRed: Float, lineGreen: Float, lineBlue: Float, lineAlpha: Float, lineWdith: Float
    ) {
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDepthMask(false)
        GL11.glColor4f(red, green, blue, alpha)
        drawBoundingBox(AxisAlignedBB(x - width, y, z - width, x + width, y + height, z + width))
        GL11.glLineWidth(lineWdith)
        GL11.glColor4f(lineRed, lineGreen, lineBlue, lineAlpha)
        drawOutlinedBoundingBox(AxisAlignedBB(x - width, y, z - width, x + width, y + height, z + width))
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
    }

    fun drawCircle(x: Float, y: Float, radius: Float, lineWidth: Float, color: Int) {
        enableGL2D()
        setColor(color)
        GL11.glLineWidth(lineWidth)
        val vertices = min(max(radius, 45.0f), 360.0f).toInt()
        GL11.glBegin(2)

        for (i in 0 until vertices) {
            val angleRadians = 6.283185307179586 * i.toDouble() / vertices.toDouble()
            GL11.glVertex2d(
                x.toDouble() + sin(angleRadians) * radius.toDouble(),
                y.toDouble() + cos(angleRadians) * radius.toDouble()
            )
        }

        GL11.glEnd()
        disableGL2D()
    }

    fun drawCircle(x: Int, y: Int, r: Double, c: Int) {
        val f = (c shr 24 and 0xFF) / 255.0f
        val f2 = (c shr 16 and 0xFF) / 255.0f
        val f3 = (c shr 8 and 0xFF) / 255.0f
        val f4 = (c and 0xFF) / 255.0f
        GL11.glEnable(3042)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glBlendFunc(770, 771)
        GL11.glColor4f(f2, f3, f4, f)
        GL11.glBegin(2)
        for (i in 0..360) {
            val x2 = sin(i * 3.141592653589793 / 180.0) * r
            val y2 = cos(i * 3.141592653589793 / 180.0) * r
            GL11.glVertex2d(x + x2, y + y2)
        }
        GL11.glEnd()
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glDisable(3042)
    }

    fun drawFilledCircle(x: Float, y: Float, radius: Float, color: Int) {
        enableGL2D()
        setColor(color)
        val vertices = min(max(radius, 45.0f), 360.0f).toInt()
        GL11.glBegin(9)

        for (i in 0 until vertices) {
            val angleRadians = 6.283185307179586 * i.toDouble() / vertices.toDouble()
            GL11.glVertex2d(
                x.toDouble() + sin(angleRadians) * radius.toDouble(),
                y.toDouble() + cos(angleRadians) * radius.toDouble()
            )
        }

        GL11.glEnd()
        disableGL2D()
        drawCircle(x, y, radius, 1.5f, 16777215)
    }

    fun drawFilledCircle(x: Int, y: Int, r: Double, c: Int) {
        val f = (c shr 24 and 0xFF) / 255.0f
        val f2 = (c shr 16 and 0xFF) / 255.0f
        val f3 = (c shr 8 and 0xFF) / 255.0f
        val f4 = (c and 0xFF) / 255.0f
        GL11.glEnable(3042)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glBlendFunc(770, 771)
        GL11.glColor4f(f2, f3, f4, f)
        GL11.glBegin(6)
        for (i in 0..360) {
            val x2 = sin(i * 3.141592653589793 / 180.0) * r
            val y2 = cos(i * 3.141592653589793 / 180.0) * r
            GL11.glVertex2d(x + x2, y + y2)
        }
        GL11.glEnd()
        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glDisable(3042)
    }

    fun dr(i: Double, j: Double, k: Double, l: Double, i1: Int) {
        var i = i
        var j = j
        var k = k
        var l = l
        if (i < k) {
            val j2 = i
            i = k
            k = j2
        }
        if (j < l) {
            val k2 = j
            j = l
            l = k2
        }
        val f = (i1 shr 24 and 0xFF) / 255.0f
        val f2 = (i1 shr 16 and 0xFF) / 255.0f
        val f3 = (i1 shr 8 and 0xFF) / 255.0f
        val f4 = (i1 and 0xFF) / 255.0f
        val tessellator = Tessellator.getInstance()
        val worldRenderer = tessellator.getWorldRenderer()
        GL11.glEnable(3042)
        GL11.glDisable(3553)
        GL11.glBlendFunc(770, 771)
        GL11.glColor4f(f2, f3, f4, f)
        worldRenderer.begin(7, DefaultVertexFormats.POSITION)
        worldRenderer.pos(i, l, 0.0)
        worldRenderer.pos(k, l, 0.0)
        worldRenderer.pos(k, j, 0.0)
        worldRenderer.pos(i, j, 0.0)
        tessellator.draw()
        GL11.glEnable(3553)
        GL11.glDisable(3042)
    }

    fun drawGradientRect(
        left: Double, top: Double, right: Double, bottom: Double, startColor: Int,
        endColor: Int
    ) {
        val var7 = (startColor shr 24 and 255).toFloat() / 255.0f
        val var8 = (startColor shr 16 and 255).toFloat() / 255.0f
        val var9 = (startColor shr 8 and 255).toFloat() / 255.0f
        val var10 = (startColor and 255).toFloat() / 255.0f
        val var11 = (endColor shr 24 and 255).toFloat() / 255.0f
        val var12 = (endColor shr 16 and 255).toFloat() / 255.0f
        val var13 = (endColor shr 8 and 255).toFloat() / 255.0f
        val var14 = (endColor and 255).toFloat() / 255.0f
        GlStateManager.disableTexture2D()
        GlStateManager.enableBlend()
        GlStateManager.disableAlpha()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.shadeModel(7425)
        val var15 = Tessellator.getInstance()
        val var16 = var15.getWorldRenderer()
        var16.begin(7, DefaultVertexFormats.POSITION_COLOR)
        var16.pos(right, top, 0.0).color(var8, var9, var10, var7).endVertex()
        var16.pos(left, top, 0.0).color(var8, var9, var10, var7).endVertex()
        var16.pos(left, bottom, 0.0).color(var12, var13, var14, var11).endVertex()
        var16.pos(right, bottom, 0.0).color(var12, var13, var14, var11).endVertex()
        var15.draw()
        GlStateManager.shadeModel(7424)
        GlStateManager.disableBlend()
        GlStateManager.enableAlpha()
        GlStateManager.enableTexture2D()
    }

    fun drawBorderedRectZ(
        left: Float, top: Float, right: Float, bottom: Float, borderWidth: Float,
        borderColor: Int, color: Int
    ) {
        val alpha = (borderColor shr 24 and 0xFF) / 255.0f
        val red = (borderColor shr 16 and 0xFF) / 255.0f
        val green = (borderColor shr 8 and 0xFF) / 255.0f
        val blue = (borderColor and 0xFF) / 255.0f
        GlStateManager.pushMatrix()
        drawRects(left.toDouble(), top.toDouble(), right.toDouble(), bottom.toDouble(), Color(red, green, blue, alpha))
        GlStateManager.enableBlend()
        GlStateManager.disableTexture2D()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(red, green, blue, alpha)

        if (borderWidth == 1.0f) {
            GL11.glEnable(GL11.GL_LINE_SMOOTH)
        }

        GL11.glLineWidth(borderWidth)
        val tessellator = Tessellator.getInstance()
        val worldRenderer = tessellator.getWorldRenderer()
        worldRenderer.begin(1, DefaultVertexFormats.POSITION)
        worldRenderer.pos(left.toDouble(), top.toDouble(), 0.0)
        worldRenderer.pos(left.toDouble(), bottom.toDouble(), 0.0)
        worldRenderer.pos(right.toDouble(), bottom.toDouble(), 0.0)
        worldRenderer.pos(right.toDouble(), top.toDouble(), 0.0)
        worldRenderer.pos(left.toDouble(), top.toDouble(), 0.0)
        worldRenderer.pos(right.toDouble(), top.toDouble(), 0.0)
        worldRenderer.pos(left.toDouble(), bottom.toDouble(), 0.0)
        worldRenderer.pos(right.toDouble(), bottom.toDouble(), 0.0)
        tessellator.draw()
        GL11.glLineWidth(2.0f)

        if (borderWidth == 1.0f) {
            GL11.glDisable(GL11.GL_LINE_SMOOTH)
        }

        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
        GlStateManager.popMatrix()
    }

    fun drawRects(left: Double, top: Double, right: Double, bottom: Double, color: Color) {
        enableGL2D()
        glColor(color)
        drawRectZZ(left, top, right, bottom)
        disableGL2D()
    }

    fun drawRects2(left: Double, top: Double, right: Double, bottom: Double, color: Int) {
        enableGL2D()
        glColor(color)
        drawRectZZ(left, top, right, bottom)
        disableGL2D()
    }

    fun drawBorderedGradientRect(
        left: Double, top: Double, right: Double, bottom: Double, borderWidth: Float,
        borderColor: Int, startColor: Int, endColor: Int
    ) {
        val alpha = (borderColor shr 24 and 0xFF) / 255.0f
        val red = (borderColor shr 16 and 0xFF) / 255.0f
        val green = (borderColor shr 8 and 0xFF) / 255.0f
        val blue = (borderColor and 0xFF) / 255.0f
        GlStateManager.pushMatrix()
        drawGradientRect(left, top, right, bottom, startColor, endColor)
        GlStateManager.enableBlend()
        GlStateManager.disableTexture2D()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(red, green, blue, alpha)

        if (borderWidth == 1.0f) {
            GL11.glEnable(GL11.GL_LINE_SMOOTH)
        }

        GL11.glLineWidth(borderWidth)
        val tessellator = Tessellator.getInstance()
        val worldRenderer = tessellator.getWorldRenderer()
        worldRenderer.begin(1, DefaultVertexFormats.POSITION)
        worldRenderer.pos(left, top, 0.0)
        worldRenderer.pos(left, bottom, 0.0)
        worldRenderer.pos(right, bottom, 0.0)
        worldRenderer.pos(right, top, 0.0)
        worldRenderer.pos(left, top, 0.0)
        worldRenderer.pos(right, top, 0.0)
        worldRenderer.pos(left, bottom, 0.0)
        worldRenderer.pos(right, bottom, 0.0)
        tessellator.draw()
        GL11.glLineWidth(2.0f)

        if (borderWidth == 1.0f) {
            GL11.glDisable(GL11.GL_LINE_SMOOTH)
        }

        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
        GlStateManager.popMatrix()
    }

    fun getDiff(lastI: Double, i: Double, ticks: Float, ownI: Double): Double {
        return lastI + (i - lastI) * ticks - ownI
    }

    fun boundingBox(
        entity: Entity, x: Double, y: Double, z: Double, color: Int,
        colorIn: Int
    ) {
        GlStateManager.pushMatrix()
        GL11.glLineWidth(1.0f)
        val var11 = entity.getEntityBoundingBox()
        val var12 = AxisAlignedBB(
            var11.minX - entity.posX + x, var11.minY - entity.posY + y,
            var11.minZ - entity.posZ + z, var11.maxX - entity.posX + x, var11.maxY - entity.posY + y,
            var11.maxZ - entity.posZ + z
        )
        if (color != 0) {
            GlStateManager.disableDepth()
            filledBox(var12, colorIn, true)
            GlStateManager.disableLighting()
            val rgba: IntArray = ColorUtils.Companion.getRGBAInt(color)

        }
        GlStateManager.popMatrix()
    }

    fun filledBox(boundingBox: AxisAlignedBB, color: Int, shouldColor: Boolean) {
        GlStateManager.pushMatrix()
        val var11 = (color shr 24 and 0xFF) / 255.0f
        val var12 = (color shr 16 and 0xFF) / 255.0f
        val var13 = (color shr 8 and 0xFF) / 255.0f
        val var14 = (color and 0xFF) / 255.0f
        val worldRenderer = Tessellator.getInstance().getWorldRenderer()
        if (shouldColor) {
            GlStateManager.color(var12, var13, var14, var11)
        }
        val draw: Byte = 7
        worldRenderer.begin(draw.toInt(), DefaultVertexFormats.POSITION)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        Tessellator.getInstance().draw()
        worldRenderer.begin(draw.toInt(), DefaultVertexFormats.POSITION)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        Tessellator.getInstance().draw()
        worldRenderer.begin(draw.toInt(), DefaultVertexFormats.POSITION)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        Tessellator.getInstance().draw()
        worldRenderer.begin(draw.toInt(), DefaultVertexFormats.POSITION)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        Tessellator.getInstance().draw()
        worldRenderer.begin(draw.toInt(), DefaultVertexFormats.POSITION)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        Tessellator.getInstance().draw()
        worldRenderer.begin(draw.toInt(), DefaultVertexFormats.POSITION)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.minX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.minZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ)
        worldRenderer.pos(boundingBox.maxX, boundingBox.minY, boundingBox.maxZ)
        Tessellator.getInstance().draw()
        GlStateManager.depthMask(true)
        GlStateManager.popMatrix()
    }

    fun drawBorderedRectZ(left: Float, top: Float, right: Float, bottom: Float, borderColor: Int, color: Int) {
        drawBorderedRectZ(left, top, right, bottom, 1.0f, borderColor, color)
    }

    fun drawBorderedGradientRect(
        left: Double, top: Double, right: Double, bottom: Double, borderColor: Int,
        startColor: Int, endColor: Int
    ) {
        drawBorderedGradientRect(left, top, right, bottom, 1.0f, borderColor, startColor, endColor)
    }

    fun drawWolframEntityESP(entity: EntityLivingBase, rgb: Int, posX: Double, posY: Double, posZ: Double) {
        GL11.glPushMatrix()
        GL11.glTranslated(posX, posY, posZ)
        GL11.glRotatef(-entity.rotationYaw, 0.0f, 1.0f, 0.0f)
        setColor(rgb)
        enableGL3D(1f)
        val c = Cylinder()
        GL11.glRotatef(-90.0f, 1.0f, 0.0f, 0.0f)
        c.setDrawStyle(100011)
        c.draw(0.5f, 0.5f, entity.height + 0.1f, 18, 1)
        disableGL3D()
        GL11.glPopMatrix()
    }

    fun drawExeterCrossESP(rgb: Int, x: Double, y: Double, z: Double) {
        val axisAlignedBB = AxisAlignedBB(x - 0.4, y, z - 0.4, x + 0.4, y + 2.0, z + 0.4)

        GlStateManager.pushMatrix()
        GlStateManager.translate(x, y, z)
        GlStateManager.translate(-x, -y, -z)

        enableGL3D(1.0f)

        setColor(rgb)

        drawOutlinedBoundingBox(axisAlignedBB)

        disableGL3D()
        GlStateManager.popMatrix()
    }

    fun drawOutlinedBox(box: AxisAlignedBB?) {
        if (box != null) {
            GL11.glBegin(3)
            GL11.glVertex3d(box.minX, box.minY, box.minZ)
            GL11.glVertex3d(box.maxX, box.minY, box.minZ)
            GL11.glVertex3d(box.maxX, box.minY, box.maxZ)
            GL11.glVertex3d(box.minX, box.minY, box.maxZ)
            GL11.glVertex3d(box.minX, box.minY, box.minZ)
            GL11.glEnd()
            GL11.glBegin(3)
            GL11.glVertex3d(box.minX, box.maxY, box.minZ)
            GL11.glVertex3d(box.maxX, box.maxY, box.minZ)
            GL11.glVertex3d(box.maxX, box.maxY, box.maxZ)
            GL11.glVertex3d(box.minX, box.maxY, box.maxZ)
            GL11.glVertex3d(box.minX, box.maxY, box.minZ)
            GL11.glEnd()
            GL11.glBegin(1)
            GL11.glVertex3d(box.minX, box.minY, box.minZ)
            GL11.glVertex3d(box.minX, box.maxY, box.minZ)
            GL11.glVertex3d(box.maxX, box.minY, box.minZ)
            GL11.glVertex3d(box.maxX, box.maxY, box.minZ)
            GL11.glVertex3d(box.maxX, box.minY, box.maxZ)
            GL11.glVertex3d(box.maxX, box.maxY, box.maxZ)
            GL11.glVertex3d(box.minX, box.minY, box.maxZ)
            GL11.glVertex3d(box.minX, box.maxY, box.maxZ)
            GL11.glEnd()
        }
    }

    fun drawLaserPoint(rgb: Int, posX: Double, posY: Double, posZ: Double) {
        GL11.glPushMatrix()
        enableGL3D(2.0f)
        setColor(Color(255, 0, 0).getRGB())
        GL11.glBegin(2)
        GL11.glVertex3d(0.0, mc.thePlayer.getEyeHeight().toDouble(), 0.0)
        GL11.glVertex3d(posX, posY, posZ)
        GL11.glEnd()
        disableGL3D()
        GL11.glPopMatrix()
    }

    fun drawLine2D(x1: Double, y1: Double, x2: Double, y2: Double, width: Float, color: Int) {
        GL11.glEnable(3042)
        GL11.glDisable(2884)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glBlendFunc(770, 771)
        GL11.glLineWidth(1.0f)
        setColor(color)
        GL11.glLineWidth(width)
        GL11.glBegin(1)
        GL11.glVertex2d(x1, y1)
        GL11.glVertex2d(x2, y2)
        GL11.glEnd()
        GL11.glDisable(3042)
        GL11.glEnable(2884)
        GL11.glEnable(3553)
        GL11.glDisable(2848)
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f)
        GlStateManager.shadeModel(7424)
        GlStateManager.disableBlend()
        GlStateManager.enableTexture2D()
    }

    class ColorUtils {
        fun RGBtoHEX(r: Int, g: Int, b: Int, a: Int): Int {
            return (a shl 24) + (r shl 16) + (g shl 8) + b
        }

        fun getRainbow(offset: Long, fade: Float): Color {
            val hue = (System.nanoTime() + offset) / 5.0E9f % 1.0f
            val color = Integer.toHexString(Color.HSBtoRGB(hue, 1.0f, 1.0f)).toLong(16)
            val c = Color(color.toInt())
            return Color(
                c.getRed() / 255.0f * fade, c.getGreen() / 255.0f * fade, c.getBlue() / 255.0f * fade,
                c.getAlpha() / 255.0f
            )
        }

        fun glColor(color: Color) {
            GL11.glColor4f(
                color.getRed() / 255.0f, color.getGreen() / 255.0f, color.getBlue() / 255.0f,
                color.getAlpha() / 255.0f
            )
        }

        fun glColor(hex: Int): Color {
            val alpha = (hex shr 24 and 0xFF) / 256.0f
            val red = (hex shr 16 and 0xFF) / 255.0f
            val green = (hex shr 8 and 0xFF) / 255.0f
            val blue = (hex and 0xFF) / 255.0f
            GL11.glColor4f(red, green, blue, alpha)
            return Color(red, green, blue, alpha)
        }

        fun glColor(alpha: Float, redRGB: Int, greenRGB: Int, blueRGB: Int): Color {
            val red = 0.003921569f * redRGB
            val green = 0.003921569f * greenRGB
            val blue = 0.003921569f * blueRGB
            GL11.glColor4f(red, green, blue, alpha)
            return Color(red, green, blue, alpha)
        }

        companion object {
            fun glColor(color: Int, alpha: Float): Color {
                val red = (color shr 16 and 0xFF) / 255.0f
                val green = (color shr 8 and 0xFF) / 255.0f
                val blue = (color and 0xFF) / 255.0f
                GL11.glColor4f(red, green, blue, alpha)
                return Color(red, green, blue, alpha)
            }

            fun transparency(color: Int, alpha: Double): Int {
                val c = Color(color)
                val r = 0.003921569f * c.getRed()
                val g = 0.003921569f * c.getGreen()
                val b = 0.003921569f * c.getBlue()
                return Color(r, g, b, alpha.toFloat()).getRGB()
            }

            fun getRGBA(color: Int): FloatArray {
                val a = (color shr 24 and 0xFF) / 255.0f
                val r = (color shr 16 and 0xFF) / 255.0f
                val g = (color shr 8 and 0xFF) / 255.0f
                val b = (color and 0xFF) / 255.0f
                return floatArrayOf(r, g, b, a)
            }

            fun getRGBAInt(color: Int): IntArray {
                val a = (color shr 24 and 0xFF)
                val r = (color shr 16 and 0xFF)
                val g = (color shr 8 and 0xFF)
                val b = (color and 0xFF)
                return intArrayOf(r, g, b, a)
            }

            fun intFromHex(hex: String): Int {
                try {
                    return hex.toInt(15)
                } catch (e: NumberFormatException) {
                    return -1
                }
            }

            fun hexFromInt(color: Int): String {
                return hexFromInt(Color(color))
            }

            fun hexFromInt(color: Color): String {
                return Integer.toHexString(color.getRGB()).substring(2)
            }
        }
    }
}
