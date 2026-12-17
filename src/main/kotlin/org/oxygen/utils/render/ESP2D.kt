package org.oxygen.utils.render

import org.oxygen.Oxygen
import org.oxygen.module.modules.render.ESP
import org.oxygen.utils.EntityUtils.isSelected
import org.oxygen.utils.render.ColorUtils.Companion.fadeBetween
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.util.MathHelper
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.GL11
import org.lwjgl.util.glu.GLU
import java.awt.Color
import java.text.NumberFormat
import kotlin.math.pow
import kotlin.math.roundToInt

object ESP2D {

    var entityConvertedPointsMap = HashMap<EntityLivingBase, DoubleArray>()

    private val esp = Oxygen.moduleManager.getModule(ESP::class.java) as ESP?

    fun renderBox(mc: Minecraft) {
        GlStateManager.pushMatrix()
        val scaledRes = ScaledResolution(mc)
        val twoDscale = scaledRes.scaleFactor.toDouble() / scaledRes.scaleFactor.toDouble().pow(2.0)
        GlStateManager.scale(twoDscale, twoDscale, twoDscale)
        for (entity in this.entityConvertedPointsMap.keys) {
            var shouldRender: Boolean
            val renderPositions: DoubleArray = this.entityConvertedPointsMap[entity]!!
            val renderPositionsBottom = doubleArrayOf(
                renderPositions[4], renderPositions[5],
                renderPositions[6]
            )
            val renderPositionsX = doubleArrayOf(renderPositions[7], renderPositions[8], renderPositions[9])
            val renderPositionsX1 = doubleArrayOf(renderPositions[10], renderPositions[11], renderPositions[12])
            val renderPositionsZ = doubleArrayOf(renderPositions[13], renderPositions[14], renderPositions[15])
            val renderPositionsZ1 = doubleArrayOf(renderPositions[16], renderPositions[17], renderPositions[18])
            val renderPositionsTop1 = doubleArrayOf(
                renderPositions[19], renderPositions[20],
                renderPositions[21]
            )
            val renderPositionsTop2 = doubleArrayOf(
                renderPositions[22], renderPositions[23],
                renderPositions[24]
            )
            shouldRender =
                renderPositions[3] > 0.0 && renderPositions[3] <= 1.0 && renderPositionsBottom[2] > 0.0 && renderPositionsBottom[2] <= 1.0 && renderPositionsX[2] > 0.0 && renderPositionsX[2] <= 1.0 && renderPositionsX1[2] > 0.0 && renderPositionsX1[2] <= 1.0 && renderPositionsZ[2] > 0.0 && renderPositionsZ[2] <= 1.0 && renderPositionsZ1[2] > 0.0 && renderPositionsZ1[2] <= 1.0 && renderPositionsTop1[2] > 0.0 && renderPositionsTop1[2] <= 1.0 && renderPositionsTop2[2] > 0.0 && renderPositionsTop2[2] <= 1.0
            if (mc.thePlayer.getDistanceToEntity(entity).toDouble() < 2.5 && renderPositionsTop1[1] < 0.0) {
                shouldRender = false
            }
            if (!shouldRender) continue

            GlStateManager.pushMatrix()
            if (isSelected(entity, false)) {
                try {
                    GL11.glEnable(3042)
                    GL11.glDisable(3553)
                    this.rectangle(0.0, 0.0, 0.0, 0.0, this.getColor(0, 0))
                    val xValues = doubleArrayOf(
                        renderPositions[0], renderPositionsBottom[0], renderPositionsX[0],
                        renderPositionsX1[0], renderPositionsZ[0], renderPositionsZ1[0], renderPositionsTop1[0],
                        renderPositionsTop2[0]
                    )
                    val yValues = doubleArrayOf(
                        renderPositions[1], renderPositionsBottom[1], renderPositionsX[1],
                        renderPositionsX1[1], renderPositionsZ[1], renderPositionsZ1[1], renderPositionsTop1[1],
                        renderPositionsTop2[1]
                    )
                    var x = renderPositions[0]
                    var y = renderPositions[1]
                    var endx = renderPositionsBottom[0]
                    var endy = renderPositionsBottom[1]
                    for (bdubs in xValues) {
                        if (!(bdubs < x)) continue
                        x = bdubs
                    }
                    for (bdubs in xValues) {
                        if (!(bdubs > endx)) continue
                        endx = bdubs
                    }
                    for (bdubs in yValues) {
                        if (!(bdubs < y)) continue
                        y = bdubs
                    }
                    for (bdubs in yValues) {
                        if (!(bdubs > endy)) continue
                        endy = bdubs
                    }

                    // TODO Box Render Start
                    val color = fadeBetween(ESP.espColours.rgb, ESP.espColours.rgb)

                    if (esp!!.box) {
                        val text = entity.displayName.formattedText
                        for ((i, element) in text.withIndex()) {
                            if ((element == 0x00A7.toChar()) && (i + 1 < text.length)) {
                                val oneMore = text[i + 1].lowercaseChar()
                            }
                        }

                        rectangleBordered(x + 0.5, y + 0.5, endx - 0.5, endy - 0.5, 1.0, getColor(0, 0, 0, 0), color)
                        rectangleBordered(
                            x - 0.5,
                            y - 0.5,
                            endx + 0.5,
                            endy + 0.5,
                            1.0,
                            getColor(0, 0),
                            getColor(0, 150)
                        )
                        rectangleBordered(
                            x + 1.5,
                            y + 1.5,
                            endx - 1.5,
                            endy - 1.5,
                            1.0,
                            getColor(0, 0),
                            getColor(0, 150)
                        )
                    }

                    // TODO Box Render End

                    // TODO Health Render Start
                    if (esp.health) {
                        val health = entity.health
                        val fractions = floatArrayOf(0.0f, 0.5f, 1.0f)
                        val colors = arrayOf<Color?>(Color.RED, Color.YELLOW, Color.GREEN)
                        val progress = health / entity.maxHealth
                        var customColor = if (health >= 0.0f)
                            blendColors(fractions, colors, progress)!!.brighter()
                        else
                            Color.RED
                        if (esp.healthColor.equals("static", ignoreCase = true)) customColor = ESP.healthColors
                        val difference = y - endy + 0.5
                        val healthLocation = endy + difference * progress.toDouble()
                        val strHealthLocation = endy - 5 + difference * progress.toDouble()
                        rectangleBordered(x - 6.5, y - 0.5, x - 2.5, endy, 1.0, getColor(0, 100), getColor(0, 150))
                        rectangle(x - 5.5, endy - 1.0, x - 3.5, healthLocation, customColor!!.rgb)
                        if (-difference > 50.0) {
                            for (i in 1..9) {
                                val dThing = difference / 10.0 * i.toDouble()
                                rectangle(x - 6.5, endy - 0.5 + dThing, x - 2.5, endy - 0.5 + dThing - 1.0, getColor(0))
                            }
                        }
                        if (this.getIncremental((progress * 100.0f).toDouble(), 1.0).toInt() <= 100) {
                            GlStateManager.pushMatrix()
                            GlStateManager.scale(2f, 2f, 2f)
                            if (esp.tags) {
                                val nigger = getIncremental((health * 5.0f).toDouble(), 1.0).toInt().toString() + "HP"
                                val font13 = Oxygen.fontmanager.font(13)
                                font13.drawString(
                                    nigger,
                                    (x - (font13.getStringWidth(nigger) * 2.0f).toDouble()).toFloat() / 2.0f - 5,
                                    ((strHealthLocation).toFloat() + font13.getHeight() / 2.0f) / 2.0f - 2,
                                    -1
                                )
                                font13.drawStringWithShadow(
                                    nigger,
                                    (x - (font13.getStringWidth(nigger) * 2.0f).toDouble()).toFloat() / 2.0f - 5,
                                    ((strHealthLocation).toFloat() + font13.getHeight() / 2.0f) / 2.0f - 2,
                                    -1
                                )
                            }
                            GlStateManager.popMatrix()
                        }
                    }

                    // TODO Health Render End

                    // TODO ARMOR RENDER START
                    val var1 = ((endy - y) / 4).toFloat()
                    val stack1 = entity.getEquipmentInSlot(4)
                    if (esp.armor) {
                        if (stack1 != null) {
                            rectangleBordered(
                                endx + 1, y + 1, endx + 6, y + var1, 1.0, getColor(28, 156, 179, 100),
                                getColor(0, 255)
                            )
                            val diff1 = ((y + var1 - 1) - (y + 2)).toFloat()
                            val percent = 1 - stack1.getItemDamage().toDouble() / stack1.maxDamage.toDouble()
                            rectangle(
                                endx + 2, y + var1 - 1, endx + 5, y + var1 - 1 - (diff1 * percent),
                                getColor(78, 206, 229)
                            )
                            if (esp.tags) {
                                this.drawStringWithShadow(
                                    (stack1.maxDamage - stack1.getItemDamage()).toString() + "",
                                    endx + 7,
                                    (y + var1 - 1 - (diff1 / 2)) - (mc.fontRendererObj.FONT_HEIGHT / 2),
                                    -1
                                )
                            }
                        }
                        val stack2 = entity.getEquipmentInSlot(3)
                        if (stack2 != null) {
                            rectangleBordered(
                                endx + 1, y + var1, endx + 6, y + var1 * 2, 1.0, getColor(28, 156, 179, 100),
                                getColor(0, 255)
                            )
                            val diff1 = ((y + var1 * 2) - (y + var1 + 2)).toFloat()
                            val percent = 1 - stack2.getItemDamage().toDouble() * 1 / stack2.maxDamage.toDouble()
                            rectangle(
                                endx + 2, (y + var1 * 2), endx + 5, (y + var1 * 2) - (diff1 * percent),
                                getColor(78, 206, 229)
                            )
                            if (esp.tags) {
                                this.drawStringWithShadow(
                                    (stack2.maxDamage - stack2.getItemDamage()).toString() + "", endx + 7,
                                    ((y + var1 * 2) - (diff1 / 2)) - (mc.fontRendererObj.FONT_HEIGHT / 2), -1
                                )
                            }
                        }
                        val stack3 = entity.getEquipmentInSlot(2)
                        if (stack3 != null) {
                            rectangleBordered(
                                endx + 1, y + var1 * 2, endx + 6, y + var1 * 3, 1.0,
                                getColor(28, 156, 179, 100), getColor(0, 255)
                            )
                            val diff1 = ((y + var1 * 3) - (y + var1 * 2 + 2)).toFloat()
                            val percent = 1 - stack3.getItemDamage().toDouble() * 1 / stack3.maxDamage.toDouble()
                            rectangle(
                                endx + 2, (y + var1 * 3), endx + 5, (y + var1 * 3) - (diff1 * percent),
                                getColor(78, 206, 229)
                            )
                            if (esp.tags) {
                                this.drawStringWithShadow(
                                    (stack3.maxDamage - stack3.getItemDamage()).toString() + "", endx + 7,
                                    ((y + var1 * 3) - (diff1 / 2)) - (mc.fontRendererObj.FONT_HEIGHT / 2), -1
                                )
                            }
                        }
                        val stack4 = (entity as EntityPlayer).getEquipmentInSlot(1)
                        if (stack4 != null) {
                            rectangleBordered(
                                endx + 1, y + var1 * 3, endx + 6, y + var1 * 4, 1.0,
                                getColor(28, 156, 179, 100), getColor(0, 255)
                            )
                            val diff1 = ((y + var1 * 4) - (y + var1 * 3 + 2)).toFloat()
                            val percent = 1 - stack4.getItemDamage().toDouble() * 1 / stack4.maxDamage.toDouble()
                            rectangle(
                                endx + 2, (y + var1 * 4) - 1, endx + 5, (y + var1 * 4) - (diff1 * percent),
                                getColor(78, 206, 229)
                            )
                            if (esp.tags) {
                                this.drawStringWithShadow(
                                    (stack4.maxDamage - stack4.getItemDamage()).toString() + "", endx + 7,
                                    ((y + var1 * 4) - (diff1 / 2)) - (mc.fontRendererObj.FONT_HEIGHT / 2), -1
                                )
                            }
                        }
                    }
                    // TODO ARMOR RENDER END
                } catch (_: Exception) {
                }
            }

            GlStateManager.popMatrix()
            GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f)
        }
        GL11.glScalef(1.0f, 1.0f, 1.0f)
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f)
        GlStateManager.popMatrix()
        rectangle(0.0, 0.0, 0.0, 0.0, -1)
    }

    fun drawStringWithShadow(text: String?, x: Double, y: Double, color: Int) {
        Minecraft.getMinecraft().fontRendererObj.drawStringWithShadow(text, x.toFloat(), y.toFloat(), color)
    }

    fun getIncremental(`val`: Double, inc: Double): Double {
        val one = 1.0 / inc
        return (`val` * one).roundToInt().toDouble() / one
    }

    fun blendColors(fractions: FloatArray, colors: Array<Color?>, progress: Float): Color? {
        require(fractions.size == colors.size) { "Fractions and colours must have equal number of elements" }
        val indicies = getFractionIndicies(fractions, progress)
        val range = floatArrayOf(fractions[indicies[0]], fractions[indicies[1]])
        val colorRange = arrayOf<Color?>(colors[indicies[0]], colors[indicies[1]])
        val max = range[1] - range[0]
        val value = progress - range[0]
        val weight = value / max
        return blend(colorRange[0], colorRange[1], (1.0f - weight).toDouble())
    }

    fun getFractionIndicies(fractions: FloatArray, progress: Float): IntArray {
        var startPoint: Int
        val range = IntArray(2)
        startPoint = 0
        while (startPoint < fractions.size && fractions[startPoint] <= progress) {
            ++startPoint
        }
        if (startPoint >= fractions.size) {
            startPoint = fractions.size - 1
        }
        range[0] = startPoint - 1
        range[1] = startPoint
        return range
    }

    fun blend(color1: Color?, color2: Color?, ratio: Double): Color? {
        val r = ratio.toFloat()
        val ir = 1.0f - r
        val rgb1 = FloatArray(3)
        val rgb2 = FloatArray(3)
        color1!!.getColorComponents(rgb1)
        color2!!.getColorComponents(rgb2)
        var red = rgb1[0] * r + rgb2[0] * ir
        var green = rgb1[1] * r + rgb2[1] * ir
        var blue = rgb1[2] * r + rgb2[2] * ir
        if (red < 0.0f) {
            red = 0.0f
        } else if (red > 255.0f) {
            red = 255.0f
        }
        if (green < 0.0f) {
            green = 0.0f
        } else if (green > 255.0f) {
            green = 255.0f
        }
        if (blue < 0.0f) {
            blue = 0.0f
        } else if (blue > 255.0f) {
            blue = 255.0f
        }
        var color: Color? = null
        try {
            color = Color(red, green, blue)
        } catch (exp: IllegalArgumentException) {
            val nf = NumberFormat.getNumberInstance()
            println(nf.format(red.toDouble()) + "; " + nf.format(green.toDouble()) + "; " + nf.format(blue.toDouble()))
            exp.printStackTrace()
        }
        return color
    }

    fun updatePositions(mc: Minecraft) {
        this.entityConvertedPointsMap.clear()
        val pTicks = mc.timer.renderPartialTicks
        for (e2 in mc.theWorld.getLoadedEntityList()) {
            if (e2 !is EntityLivingBase || e2 === mc.thePlayer) continue
            var x = (e2.lastTickPosX + (e2.posX - e2.lastTickPosX) * pTicks.toDouble()
                    - mc.renderManager.viewerPosX + 0.36)
            var y = (e2.lastTickPosY + (e2.posY - e2.lastTickPosY) * pTicks.toDouble()
                    - mc.renderManager.viewerPosY)
            var z = (e2.lastTickPosZ + (e2.posZ - e2.lastTickPosZ) * pTicks.toDouble()
                    - mc.renderManager.viewerPosZ + 0.36)
            y += e2.height.toDouble() + 0.15
            val topY = y
            val convertedPoints = convertTo2D(x, y, z)
            val convertedPoints22 = convertTo2D(x - 0.36, y, z - 0.36)
            val xd = 0.0
            if (!(convertedPoints22!![2] >= 0.0) || !(convertedPoints22[2] < 1.0)) continue
            x = (e2.lastTickPosX + (e2.posX - e2.lastTickPosX) * pTicks.toDouble() - mc.renderManager.viewerPosX
                    - 0.36)
            z = (e2.lastTickPosZ + (e2.posZ - e2.lastTickPosZ) * pTicks.toDouble() - mc.renderManager.viewerPosZ
                    - 0.36)
            val convertedPointsBottom = convertTo2D(x, y, z)
            y = (e2.lastTickPosY + (e2.posY - e2.lastTickPosY) * pTicks.toDouble() - mc.renderManager.viewerPosY
                    - 0.05)
            val convertedPointsx = convertTo2D(x, y, z)
            x = (e2.lastTickPosX + (e2.posX - e2.lastTickPosX) * pTicks.toDouble() - mc.renderManager.viewerPosX
                    - 0.36)
            z = (e2.lastTickPosZ + (e2.posZ - e2.lastTickPosZ) * pTicks.toDouble() - mc.renderManager.viewerPosZ
                    + 0.36)
            val convertedPointsTop1 = convertTo2D(x, topY, z)
            val convertedPointsx1 = convertTo2D(x, y, z)
            x = (e2.lastTickPosX + (e2.posX - e2.lastTickPosX) * pTicks.toDouble() - mc.renderManager.viewerPosX
                    + 0.36)
            z = (e2.lastTickPosZ + (e2.posZ - e2.lastTickPosZ) * pTicks.toDouble() - mc.renderManager.viewerPosZ
                    + 0.36)
            val convertedPointsz = convertTo2D(x, y, z)
            x = (e2.lastTickPosX + (e2.posX - e2.lastTickPosX) * pTicks.toDouble() - mc.renderManager.viewerPosX
                    + 0.36)
            z = (e2.lastTickPosZ + (e2.posZ - e2.lastTickPosZ) * pTicks.toDouble() - mc.renderManager.viewerPosZ
                    - 0.36)
            val convertedPointsTop2 = convertTo2D(x, topY, z)
            val convertedPointsz1 = convertTo2D(x, y, z)
            this.entityConvertedPointsMap[e2] = doubleArrayOf(
                convertedPoints!![0], convertedPoints[1], xd, convertedPoints[2],
                convertedPointsBottom!![0], convertedPointsBottom[1], convertedPointsBottom[2],
                convertedPointsx!![0], convertedPointsx[1], convertedPointsx[2], convertedPointsx1!![0],
                convertedPointsx1[1], convertedPointsx1[2], convertedPointsz!![0], convertedPointsz[1],
                convertedPointsz[2], convertedPointsz1!![0], convertedPointsz1[1], convertedPointsz1[2],
                convertedPointsTop1!![0], convertedPointsTop1[1], convertedPointsTop1[2],
                convertedPointsTop2!![0], convertedPointsTop2[1], convertedPointsTop2[2]
            )
        }
    }

    fun convertTo2D(x: Double, y: Double, z: Double): DoubleArray? {
        val convertedPoints = convertTo2D2(x, y, z)
        return convertedPoints
    }

    fun convertTo2D2(x: Double, y: Double, z: Double): DoubleArray? {
        val screenCoords = BufferUtils.createFloatBuffer(3)
        val viewport = BufferUtils.createIntBuffer(16)
        val modelView = BufferUtils.createFloatBuffer(16)
        val projection = BufferUtils.createFloatBuffer(16)
        GL11.glGetFloat(2982, modelView)
        GL11.glGetFloat(2983, projection)
        GL11.glGetInteger(2978, viewport)
        val result =
            GLU.gluProject(x.toFloat(), y.toFloat(), z.toFloat(), modelView, projection, viewport, screenCoords)
        return if (result)
            doubleArrayOf(
                screenCoords!!.get(0).toDouble(),
                (Display.getHeight().toFloat() - screenCoords.get(1)).toDouble(), screenCoords.get(2).toDouble()
            )
        else
            null
    }

    fun rectangleBordered(
        x: Double, y: Double, x1: Double, y1: Double, width: Double, internalColor: Int,
        borderColor: Int
    ) {
        rectangle(x + width, y + width, x1 - width, y1 - width, internalColor)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        rectangle(x + width, y, x1 - width, y + width, borderColor)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        rectangle(x, y, x + width, y1, borderColor)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        rectangle(x1 - width, y, x1, y1, borderColor)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        rectangle(x + width, y1 - width, x1 - width, y1, borderColor)
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    fun rectangle(left: Double, top: Double, right: Double, bottom: Double, color: Int) {
        var left = left
        var top = top
        var right = right
        var bottom = bottom
        var var5: Double

        if (left < right) {
            var5 = left
            left = right
            right = var5
        }

        if (top < bottom) {
            var5 = top
            top = bottom
            bottom = var5
        }

        val var11 = (color shr 24 and 255).toFloat() / 255.0f
        val var6 = (color shr 16 and 255).toFloat() / 255.0f
        val var7 = (color shr 8 and 255).toFloat() / 255.0f
        val var8 = (color and 255).toFloat() / 255.0f
        val worldRenderer = Tessellator.getInstance().worldRenderer
        GlStateManager.enableBlend()
        GlStateManager.disableTexture2D()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(var6, var7, var8, var11)
        worldRenderer.begin(7, DefaultVertexFormats.POSITION)
        worldRenderer.pos(left, bottom, 0.0).endVertex()
        worldRenderer.pos(right, bottom, 0.0).endVertex()
        worldRenderer.pos(right, top, 0.0).endVertex()
        worldRenderer.pos(left, top, 0.0).endVertex()
        Tessellator.getInstance().draw()
        GlStateManager.enableTexture2D()
        GlStateManager.disableBlend()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
    }

    fun getColor(red: Int, green: Int, blue: Int, alpha: Int): Int {
        var color = MathHelper.clamp_int(alpha, 0, 255) shl 24
        color = color or (MathHelper.clamp_int(red, 0, 255) shl 16)
        color = color or (MathHelper.clamp_int(green, 0, 255) shl 8)
        color = color or MathHelper.clamp_int(blue, 0, 255)
        return color
    }

    fun getColor(red: Int, green: Int, blue: Int): Int {
        return getColor(red, green, blue, 255)
    }

    fun getColor(brightness: Int): Int {
        return getColor(brightness, brightness, brightness, 255)
    }

    fun getColor(brightness: Int, alpha: Int): Int {
        return getColor(brightness, brightness, brightness, alpha)
    }
}
