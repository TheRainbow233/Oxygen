package org.oxygen.module.modules.render

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.Render2DEvent
import org.oxygen.event.events.Render3DEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ColorSetting
import org.oxygen.utils.render.ColorUtils
import org.oxygen.utils.render.RenderUtil
import net.minecraft.block.Block
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.BlockPos
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3
import org.lwjgl.opengl.GL11
import java.awt.Color
import kotlin.math.abs
import kotlin.math.exp

@ModuleInfo(name = "BlockOverlay", category = Category.Render)
class BlockOverlay : Module() {
    val blockColor = setting(ColorSetting("BlockColor", Color.WHITE.rgb, false))
    private val renderString by setting(BooleanValue("RenderString", true))

    private companion object {
        const val HOLD_MS = 70f
        const val LINGER_MS = 90f
        const val MOVE_SPEED = 18f
        const val FADE_SPEED = 16f
    }

    private var target: BlockPos? = null
    private var candidate: BlockPos? = null
    private var holdTimer = 0f
    private var lingerTimer = 0f
    private var alpha = 0f

    private val bounds = FloatArray(6)
    private var boundsPlaced = false
    private var lastFrameNanos = 0L

    override fun onEnable() = clear()
    override fun onDisable() = clear()

    private fun clear() {
        target = null
        candidate = null
        holdTimer = 0f
        lingerTimer = 0f
        alpha = 0f
        boundsPlaced = false
        lastFrameNanos = 0L
    }

    @EventTarget
    private fun onRender(event: Render2DEvent?) {
        if (!inGame) return
        if (!this.renderString || alpha <= 0.35f) return
        val pos = target ?: return
        val fr = this.mc.fontRendererObj
        val block = this.mc.theWorld.getBlockState(pos).block
        val id = Block.getIdFromBlock(block)
        val s = block.localizedName + " ID:" + id
        val s2 = block.localizedName
        val s3 = " ID:$id"
        val res = ScaledResolution(this.mc)
        val x = res.scaledWidth / 2 + 10
        val y = res.scaledHeight / 2 + 2
        RenderUtil.drawRect(
            x.toFloat().toDouble(),
            y.toFloat().toDouble(),
            (x + fr.getStringWidth(s) + 5).toFloat().toDouble(),
            (y + fr.FONT_HEIGHT + 0.5f).toDouble(),
            RenderUtil.reAlpha(ColorUtils.BLACK.color, 0.7f * alpha)
        )
        fr.drawString(s2, (x + 2), (y) + 1, ColorUtils.WHITE.color)
        fr.drawString(s3, x + fr.getStringWidth(s2) + 2, (y) + 1, ColorUtils.GREY.color)
    }

    @EventTarget
    private fun onRender(event: Render3DEvent?) {
        if (!inGame) return
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 1f / 60f
        else ((now - lastFrameNanos) / 1.0e9f).coerceIn(0f, 0.05f)
        lastFrameNanos = now

        updateTarget(event?.partialTicks ?: mc.timer.renderPartialTicks, dt)
        if (alpha <= 0.004f || !boundsPlaced) return

        val rm = mc.renderManager
        val x0 = bounds[0] - rm.viewerPosX
        val y0 = bounds[1] - rm.viewerPosY
        val z0 = bounds[2] - rm.viewerPosZ
        val x1 = bounds[3] - rm.viewerPosX
        val y1 = bounds[4] - rm.viewerPosY
        val z1 = bounds[5] - rm.viewerPosZ

        val color = blockColor.toAwtColor()
        val r = color.red / 255.0f
        val g = color.green / 255.0f
        val b = color.blue / 255.0f
        val box = AxisAlignedBB(x0, y0, z0, x1, y1, z1)

        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)

        GL11.glColor4f(r, g, b, 0.15f * alpha)
        RenderUtil.drawBoundingBox(box)
        GL11.glColor4f(r, g, b, 1.0f * alpha)
        GL11.glLineWidth(0.5f)
        RenderUtil.drawOutlinedBoundingBox(box)

        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f)
    }

    private fun updateTarget(partialTicks: Float, dt: Float) {
        val raw = targetBlockPos(partialTicks)
        if (raw != null) {
            lingerTimer = 0f
            if (raw != target) {
                if (raw != candidate) {
                    candidate = raw
                    holdTimer = 0f
                }
                holdTimer += dt * 1000f
                if (target == null || holdTimer >= HOLD_MS) {
                    switchTarget(raw)
                }
            } else {
                candidate = null
                holdTimer = 0f
            }
        } else {
            candidate = null
            holdTimer = 0f
            if (target != null) {
                lingerTimer += dt * 1000f
                if (lingerTimer >= LINGER_MS) {
                    target = null
                }
            }
        }

        val t = target
        if (t != null && boundsPlaced) {
            val k = 1f - exp(-dt * MOVE_SPEED)
            val gx0 = t.x.toFloat()
            val gy0 = t.y.toFloat()
            val gz0 = t.z.toFloat()
            val gx1 = t.x + 1f
            val gy1 = t.y + 1f
            val gz1 = t.z + 1f
            bounds[0] += (gx0 - bounds[0]) * k
            bounds[1] += (gy0 - bounds[1]) * k
            bounds[2] += (gz0 - bounds[2]) * k
            bounds[3] += (gx1 - bounds[3]) * k
            bounds[4] += (gy1 - bounds[4]) * k
            bounds[5] += (gz1 - bounds[5]) * k
        }

        val active = target != null && lingerTimer == 0f
        val kf = 1f - exp(-dt * FADE_SPEED)
        alpha += ((if (active) 1f else 0f) - alpha) * kf
        if (target == null && alpha < 0.004f) {
            alpha = 0f
            boundsPlaced = false
        }
    }

    private fun switchTarget(next: BlockPos) {
        val old = target
        if (!boundsPlaced || old == null) {
            snapBounds(next)
        } else if (abs(next.x - old.x) + abs(next.y - old.y) + abs(next.z - old.z) > 4) {
            snapBounds(next)
        }
        target = next
        candidate = null
        holdTimer = 0f
        lingerTimer = 0f
    }

    private fun snapBounds(pos: BlockPos) {
        bounds[0] = pos.x.toFloat()
        bounds[1] = pos.y.toFloat()
        bounds[2] = pos.z.toFloat()
        bounds[3] = pos.x + 1f
        bounds[4] = pos.y + 1f
        bounds[5] = pos.z + 1f
        boundsPlaced = true
    }

    private fun targetBlockPos(partialTicks: Float): BlockPos? {
        val player = this.player ?: return null
        val world = this.world ?: return null
        val eye = player.getPositionEyes(partialTicks)
        val look = player.getLook(partialTicks)
        val reach = mc.playerController.blockReachDistance.toDouble()
        val end = Vec3(
            eye.xCoord + look.xCoord * reach,
            eye.yCoord + look.yCoord * reach,
            eye.zCoord + look.zCoord * reach
        )
        val hit = world.rayTraceBlocks(eye, end, false, false, true) ?: return null
        return if (hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) hit.blockPos else null
    }
}
