package org.oxygen.module.modules.combat

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.Render3DEvent
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.EntityUtils
import org.oxygen.utils.rotation.Rotation
import org.oxygen.utils.rotation.RotationManager
import org.oxygen.utils.rotation.RotationPriority
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemBow
import net.minecraft.util.MathHelper
import net.minecraft.util.Vec3
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@ModuleInfo(name = "BowAimBot", category = Category.Combat)
class BowAimBot : Module() {

    private val rotationMode by setting(ModeValue("Rotation", "Silent", arrayOf("Silent", "Client")))
    private val predictTicks by setting(NumberValue("PredictTicks", 2.0, 0.0, 20.0, 1.0))
    private val bowFov by setting(NumberValue("BowFOV", 90.0, 10.0, 360.0, 1.0))
    private val bowRange by setting(NumberValue("BowRange", 64.0, 8.0, 128.0, 1.0))
    private val bowSmooth by setting(NumberValue("BowSmooth", 30.0, 5.0, 100.0, 1.0))
    private val ignoreWalls by setting(BooleanValue("IgnoreWalls", true))

    private var bowTargetYaw = Float.NaN
    private var bowTargetPitch = Float.NaN

    override fun onEnable() {
        cancelBowAim()
    }

    override fun onDisable() {
        cancelBowAim()
    }

    private fun cancelBowAim() {
        bowTargetYaw = Float.NaN
        bowTargetPitch = Float.NaN
    }

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        val player = this.player ?: return
        val world = this.world ?: return

        val useItem = player.itemInUse
        if (!player.isUsingItem || useItem == null || useItem.item !is ItemBow) {
            cancelBowAim()
            return
        }

        val bestTarget = findBestTarget(player) ?: run {
            cancelBowAim()
            return
        }

        val useTicks = 72000 - player.getItemInUseCount()
        var charge = useTicks.toFloat() / 20.0f
        charge = (charge * charge + charge * 2.0f) / 3.0f
        if (charge > 1.0f) charge = 1.0f
        val velocity = charge * 3.0

        val predicted = predictPosition(bestTarget, predictTicks.toInt())
        val dx = predicted.xCoord - player.posX
        val dz = predicted.zCoord - player.posZ
        val dy = (predicted.yCoord + bestTarget.getEyeHeight()) -
                (player.posY + player.getEyeHeight())

        val targetPitch = computeProjectilePitch(dx, dz, dy, velocity)
        if (targetPitch.isNaN()) {
            cancelBowAim()
            return
        }
        val targetYaw = MathHelper.wrapAngleTo180_float(
            Math.toDegrees(atan2(dz, dx)).toFloat() - 90.0f
        )

        bowTargetYaw = targetYaw
        bowTargetPitch = targetPitch

        if (rotationMode.equals("Silent", ignoreCase = true)) {
            RotationManager.setRotations(
                Rotation(targetYaw, targetPitch),
                bowSmooth,
                RotationPriority.Medium,
                1
            )
        }
    }

    @EventTarget
    fun onRender3D(event: Render3DEvent) {
        if (!rotationMode.equals("Client", ignoreCase = true)) return
        if (bowTargetYaw.isNaN() || bowTargetPitch.isNaN()) return
        val player = this.player ?: return

        val factor = (bowSmooth.toFloat() / 100.0f * event.partialTicks).coerceIn(0f, 1f)
        if (factor <= 0f) return
        val currentYaw = player.rotationYaw
        player.rotationYaw = currentYaw + MathHelper.wrapAngleTo180_float(bowTargetYaw - currentYaw) * factor
        player.rotationPitch += (bowTargetPitch - player.rotationPitch) * factor
    }

    private fun computeProjectilePitch(dx: Double, dz: Double, dy: Double, velocity: Double): Float {
        val horizontalDist = sqrt(dx * dx + dz * dz)
        if (horizontalDist < 1.0e-4) return Float.NaN
        val v2 = velocity * velocity
        if (v2 < 1.0e-6) return Float.NaN
        val v4 = v2 * v2
        val g = 0.05

        val discriminant = v4 - g * (g * horizontalDist * horizontalDist + 2.0 * dy * v2)
        if (discriminant < 0.0) return Float.NaN

        val tanTheta = (v2 - sqrt(discriminant)) / (g * horizontalDist)
        val pitch = -Math.toDegrees(atan(tanTheta)).toFloat()
        return if (pitch.isNaN()) Float.NaN else pitch.coerceIn(-90.0f, 90.0f)
    }

    private fun findBestTarget(player: EntityPlayer): EntityPlayer? {
        var best: EntityPlayer? = null
        var bestScore = Double.MAX_VALUE
        val halfFov = bowFov.toFloat() / 2.0f
        val rangeSq = bowRange * bowRange
        val world = this.world ?: return null

        for (candidate in world.playerEntities) {
            if (candidate === player) continue
            if (!candidate.isEntityAlive || candidate.isDead) continue
            if (!EntityUtils.isSelected(candidate, true)) continue

            val dx = candidate.posX - player.posX
            val dz = candidate.posZ - player.posZ
            val distSq = dx * dx + dz * dz
            if (distSq > rangeSq) continue

            val yawTo = Math.toDegrees(atan2(dz, dx)).toFloat() - 90.0f
            val yawDiff = abs(MathHelper.wrapAngleTo180_float(yawTo - player.rotationYaw))
            if (yawDiff > halfFov) continue

            if (!ignoreWalls && !player.canEntityBeSeen(candidate)) continue

            val score = yawDiff * sqrt(distSq)
            if (score < bestScore) {
                best = candidate
                bestScore = score
            }
        }
        return best
    }

    private fun predictPosition(entity: EntityPlayer, ticks: Int): Vec3 {
        val motionX = entity.posX - entity.lastTickPosX
        val motionY = entity.posY - entity.lastTickPosY
        val motionZ = entity.posZ - entity.lastTickPosZ
        return Vec3(
            entity.posX + motionX * ticks,
            entity.posY + motionY * ticks,
            entity.posZ + motionZ * ticks
        )
    }
}
