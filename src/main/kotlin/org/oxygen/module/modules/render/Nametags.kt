package org.oxygen.module.modules.render

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.Render2DEvent
import org.oxygen.event.events.Render3DEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.gui.hud.withAlpha
import org.oxygen.module.modules.combat.AntiBot
import org.oxygen.module.modules.player.Teams
import org.oxygen.module.setting.BooleanValue
import org.oxygen.utils.EntityUtils
import org.oxygen.utils.render.BlurEngine
import org.oxygen.utils.render.ColorUtils
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.item.EnumRarity
import net.minecraft.item.ItemArmor
import net.minecraft.item.ItemBow
import net.minecraft.item.ItemStack
import net.minecraft.util.MathHelper
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.GL11
import org.lwjgl.util.glu.GLU
import java.awt.Color
import java.lang.Math.PI
import java.lang.Math.atan2
import kotlin.math.ceil

@ModuleInfo(name = "NameTags", category = Category.Render)
class Nametags : Module() {

    private val entityPositions = HashMap<EntityLivingBase, DoubleArray>()

    private val armor by setting(BooleanValue("Armor", true))
    private val blur by setting(BooleanValue("Blur", true))

    @EventTarget
    private fun onRender2D(event: Render2DEvent) {
        renderNew()
    }

    @EventTarget
    private fun onRender3D(event: Render3DEvent) {
        try {
            updatePositions()
        } catch (_: Exception) {
        }
    }

    private fun renderNew() {
        try {
            val scaledRes = ScaledResolution(mc)
            val scale = scaledRes.scaleFactor.toFloat()
            val font = Oxygen.fontmanager.font(16)

            val antiBot = Oxygen.moduleManager.getModule(AntiBot::class.java) as AntiBot
            val teams = Oxygen.moduleManager.getModule(Teams::class.java) as Teams
            val useBlur = blur && BlurEngine.isAvailable()

            val tags = ArrayList<TagEntry>(entityPositions.size)
            for ((ent, renderPositions) in entityPositions) {
                if (!EntityUtils.isSelected(ent, false)) {
                    continue
                }
                if (renderPositions[3] < 0.0 || renderPositions[3] >= 1.0) {
                    continue
                }

                val tag = (if (antiBot.isBot(ent)) "${SECTION}9[BOT]" else "") +
                        (if (teams.isOnSameTeam(ent)) "${SECTION}b[TEAM]" else "") + SECTION + "f"
                val name = ent.name.replace(COLOR_CODE_REGEX, "")
                val label = tag + name

                tags.add(
                    TagEntry(
                        ent,
                        (renderPositions[0] / scale).toFloat(),
                        (renderPositions[1] / scale).toFloat(),
                        label,
                        font.getStringWidth(label.replace(COLOR_CODE_REGEX, "")).toFloat() + 14f
                    )
                )
            }

            if (useBlur) {
                for (t in tags) {
                    BlurEngine.panel(
                        t.x - t.width / 2f,
                        t.y - TAG_OFFSET - TAG_HEIGHT,
                        t.width,
                        TAG_HEIGHT
                    ).tint(withAlpha(Color(0x25, 0x22, 0x29), 0.62f)).draw()
                }
            }

            for (t in tags) {
                val ent = t.ent
                val allWidth = t.width

                GlStateManager.pushMatrix()
                GlStateManager.translate(t.x.toDouble(), t.y.toDouble(), 0.0)
                GlStateManager.scale(1f, 1f, 1f)
                GlStateManager.translate(0.0, -TAG_OFFSET.toDouble(), 0.0)

                if (!useBlur) {
                    RenderUtil.drawRect(
                        (-allWidth / 2).toDouble(), -TAG_HEIGHT.toDouble(),
                        (allWidth / 2).toDouble(), 0.0,
                        ColorUtils.getColor(0, TAG_BG_ALPHA)
                    )
                }
                font.drawStringWithShadow(t.label, -allWidth / 2 + 7.5f, -13f, ColorUtils.WHITE.color)

                val nowHealth = ceil((ent.health + ent.absorptionAmount).toDouble()).toFloat()
                val maxHealth = ent.maxHealth + ent.absorptionAmount
                val healthP = if (maxHealth <= 0f) 0f else (nowHealth / maxHealth).coerceIn(0f, 1f)

                var color = ColorUtils.WHITE.color
                var text = ent.displayName.formattedText

                text = text.replace(if (text.contains("[") && text.contains("]")) "${SECTION}7" else "", "")

                for (i in text.indices) {
                    if (text[i] == SECTION_CHAR && i + 1 < text.length) {
                        val oneMore = Character.toLowerCase(text[i + 1])
                        val colorCode = "0123456789abcdefklmnorg".indexOf(oneMore)
                        if (colorCode < 16) {
                            try {
                                color = RenderUtil.reAlpha(mc.fontRendererObj.getColorCode(oneMore), 1f)
                            } catch (_: ArrayIndexOutOfBoundsException) {
                            }
                        }
                    }
                }

                RenderUtil.drawRect(
                    (-allWidth / 2).toDouble(), -2.0,
                    (-allWidth / 2 + allWidth * healthP).toDouble(), 0.0,
                    RenderUtil.reAlpha(color, 0.8f)
                )

                if (armor) {
                    renderArmorItems(ent)
                }
                GlStateManager.popMatrix()
            }
        } catch (ex: Exception) {
            ex.printStackTrace()
        }
    }

    private fun renderArmorItems(ent: EntityLivingBase) {
        val itemsToRender = ArrayList<ItemStack>()
        for (i in 0 until 5) {
            val stack = ent.getEquipmentInSlot(i)
            if (stack != null) {
                itemsToRender.add(stack)
            }
        }

        var x = -(itemsToRender.size * 9) - 3

        for (stack in itemsToRender) {
            GlStateManager.pushMatrix()
            RenderHelper.enableGUIStandardItemLighting()
            GlStateManager.disableAlpha()
            GlStateManager.clear(256)
            mc.renderItem.zLevel = -150.0f
            fixGlintShit()
            mc.renderItem.renderItemIntoGUI(stack, x + 6, -32)
            mc.renderItem.renderItemOverlays(mc.fontRendererObj, stack, x + 6, -32)
            mc.renderItem.zLevel = 0.0f
            x += 6
            GlStateManager.enableAlpha()
            RenderHelper.disableStandardItemLighting()
            GlStateManager.popMatrix()

            var y = 0
            val c10 = Oxygen.fontmanager.font(10)
            val sLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack)
            val fLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack)
            val kLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, stack)

            if (sLevel > 0) {
                drawEnchantTag("Sh" + getColor(sLevel) + sLevel, x, y)
                y += c10.getHeight() - 2
            }
            if (fLevel > 0) {
                drawEnchantTag("Fir" + getColor(fLevel) + fLevel, x, y)
                y += c10.getHeight() - 2
            }
            if (kLevel > 0) {
                drawEnchantTag("Kb" + getColor(kLevel) + kLevel, x, y)
            } else if (stack.item is ItemArmor) {
                val pLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack)
                val tLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.thorns.effectId, stack)
                val uLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack)
                if (pLevel > 0) {
                    drawEnchantTag("P" + getColor(pLevel) + pLevel, x, y)
                    y += c10.getHeight() - 2
                }
                if (tLevel > 0) {
                    drawEnchantTag("Th" + getColor(tLevel) + tLevel, x, y)
                    y += c10.getHeight() - 2
                }
                if (uLevel > 0) {
                    drawEnchantTag("Unb" + getColor(uLevel) + uLevel, x, y)
                }
            } else if (stack.item is ItemBow) {
                val powLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.power.effectId, stack)
                val punLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.punch.effectId, stack)
                val fireLevel = EnchantmentHelper.getEnchantmentLevel(Enchantment.flame.effectId, stack)
                if (powLevel > 0) {
                    drawEnchantTag("Pow" + getColor(powLevel) + powLevel, x, y)
                    y += c10.getHeight() - 2
                }
                if (punLevel > 0) {
                    drawEnchantTag("Pun" + getColor(punLevel) + punLevel, x, y)
                    y += c10.getHeight() - 2
                }
                if (fireLevel > 0) {
                    drawEnchantTag("Fir" + getColor(fireLevel) + fireLevel, x, y)
                }
            } else if (stack.rarity == EnumRarity.EPIC) {
                drawEnchantTag("${SECTION}6${SECTION}lGod", (x - 0.5f).toInt(), y + 12)
            }
            x += 12
        }
    }

    private fun fixGlintShit() {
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

    private fun drawEnchantTag(text: String, x: Int, y: Int) {
        GlStateManager.pushMatrix()
        GlStateManager.disableDepth()
        val px = (x * 1.05).toInt()
        val py = y - 6
        Oxygen.fontmanager.font(10)
            .drawStringWithShadow(text, (px + 9).toFloat(), (-30 - py).toFloat(), ColorUtils.getColor(255))
        GlStateManager.enableDepth()
        GlStateManager.popMatrix()
    }

    private fun getColor(level: Int): String = when {
        level == 2 -> "${SECTION}a"
        level == 3 -> "${SECTION}3"
        level == 4 -> "${SECTION}4"
        level >= 5 -> "${SECTION}6"
        else -> "${SECTION}f"
    }

    private fun updatePositions() {
        entityPositions.clear()
        val pTicks = mc.timer.renderPartialTicks
        for (ent in mc.theWorld.loadedEntityList) {
            if (ent !is EntityLivingBase) {
                continue
            }
            if (!EntityUtils.isSelected(ent, false)) {
                continue
            }
            val x = ent.lastTickPosX + (ent.posX - ent.lastTickPosX) * pTicks - mc.renderManager.viewerPosX
            val y = ent.lastTickPosY + (ent.posY - ent.lastTickPosY) * pTicks - mc.renderManager.viewerPosY + ent.height + 0.2
            val z = ent.lastTickPosZ + (ent.posZ - ent.lastTickPosZ) * pTicks - mc.renderManager.viewerPosZ

            val base = convertTo2D(x, y, z) ?: continue
            if (base[2] < 0.0 || base[2] >= 1.0) {
                continue
            }
            val head = convertTo2D(x, y + 1.0, z, ent) ?: continue
            val feet = convertTo2D(x, y, z, ent) ?: continue
            entityPositions[ent] = doubleArrayOf(base[0], base[1], Math.abs(head[1] - feet[1]), base[2])
        }
    }

    private fun getRotationFromPosition(x: Double, z: Double, y: Double): FloatArray {
        val xDiff = x - mc.thePlayer.posX
        val zDiff = z - mc.thePlayer.posZ
        val yDiff = y - mc.thePlayer.posY - 1.2
        val dist = MathHelper.sqrt_double(xDiff * xDiff + zDiff * zDiff)
        val yaw = (atan2(zDiff, xDiff) * 180.0 / PI - 90.0).toFloat()
        val pitch = (-atan2(yDiff, dist.toDouble()) * 180.0 / PI).toFloat()
        return floatArrayOf(yaw, pitch)
    }

    private fun convertTo2D(x: Double, y: Double, z: Double, ent: Entity): DoubleArray? {
        val pTicks = mc.timer.renderPartialTicks
        val prevYaw = mc.renderViewEntity.rotationYaw
        val prevPrevYaw = mc.renderViewEntity.prevRotationYaw
        val rotations = getRotationFromPosition(
            ent.lastTickPosX + (ent.posX - ent.lastTickPosX) * pTicks,
            ent.lastTickPosZ + (ent.posZ - ent.lastTickPosZ) * pTicks,
            ent.lastTickPosY + (ent.posY - ent.lastTickPosY) * pTicks - 1.6
        )
        mc.renderViewEntity.rotationYaw = rotations[0]
        mc.renderViewEntity.prevRotationYaw = rotations[0]
        mc.entityRenderer.setupCameraTransform(pTicks, 0)
        val convertedPoints = convertTo2D(x, y, z)
        mc.renderViewEntity.rotationYaw = prevYaw
        mc.renderViewEntity.prevRotationYaw = prevPrevYaw
        mc.entityRenderer.setupCameraTransform(pTicks, 0)
        return convertedPoints
    }

    private fun convertTo2D(x: Double, y: Double, z: Double): DoubleArray? {
        val screenCoords = BufferUtils.createFloatBuffer(3)
        val viewport = BufferUtils.createIntBuffer(16)
        val modelView = BufferUtils.createFloatBuffer(16)
        val projection = BufferUtils.createFloatBuffer(16)
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, modelView)
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection)
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewport)
        val result = GLU.gluProject(
            x.toFloat(), y.toFloat(), z.toFloat(),
            modelView, projection, viewport, screenCoords
        )
        return if (result) {
            doubleArrayOf(
                screenCoords[0].toDouble(),
                (Display.getHeight() - screenCoords[1]).toDouble(),
                screenCoords[2].toDouble()
            )
        } else {
            null
        }
    }

    companion object {
        private const val SECTION = "\u00a7"
        private const val SECTION_CHAR = '\u00a7'
        private val COLOR_CODE_REGEX = Regex("$SECTION.")

        private const val TAG_OFFSET = 2.5f

        private const val TAG_HEIGHT = 14f

        private const val TAG_BG_ALPHA = 150

        private const val TAG_BLUR_ALPHA = 100
    }
}

private class TagEntry(
    val ent: EntityLivingBase,
    val x: Float,
    val y: Float,
    val label: String,
    val width: Float
)
