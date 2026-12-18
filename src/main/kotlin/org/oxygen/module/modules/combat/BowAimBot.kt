package org.oxygen.module.modules.combat

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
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
import org.oxygen.utils.rotation.RotationUtils
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemBow
import net.minecraft.util.MathHelper
import net.minecraft.util.Vec3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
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

    override fun onEnable() {
        resetState()
    }

    override fun onDisable() {
        resetState()
    }

    private fun resetState() {
    }

    @EventTarget
    private fun onUpdate(event: UpdateEvent) {
        val player = this.player ?: return

        val useItem = player.itemInUse
        if (!player.isUsingItem || useItem == null || useItem.item !is ItemBow) {
            return
        }

        val target = findBestTarget(player) ?: return

        val useTicks = 72000 - player.getItemInUseCount()
        if (useTicks <= 0) return
        var charge = useTicks.toFloat() / 20.0f
        charge = (charge * charge + charge * 2.0f) / 3.0f
        if (charge > 1.0f) charge = 1.0f
        val velocity = charge * 3.0
        if (velocity < 0.3) return

        val startY = player.posY + player.eyeHeight - 0.1

        var predicted = predictPosition(target, predictTicks)
        var aimYaw = player.rotationYaw
        var aimPitch = 0f
        var solved = false

        repeat(3) {
            // Arrow spawns 0.16 blocks sideways from the player along -cos/-sin(yaw).
            val yawRad = Math.toRadians(aimYaw.toDouble())
            val startX = player.posX - cos(yawRad) * ARROW_SIDE_OFFSET
            val startZ = player.posZ - sin(yawRad) * ARROW_SIDE_OFFSET
            val targetY = predicted.yCoord + target.eyeHeight
            val dx = predicted.xCoord - startX
            val dz = predicted.zCoord - startZ
            val horizontal = sqrt(dx * dx + dz * dz)
            if (horizontal < 1.0e-3) return

            val result = solveBallistic(horizontal, targetY - startY, velocity) ?: return
            aimYaw = MathHelper.wrapAngleTo180_float(Math.toDegrees(atan2(dz, dx)).toFloat() - 90.0f)
            aimPitch = result.pitch
            solved = true

            predicted = predictPosition(target, predictTicks + result.ticks)
        }
        if (!solved) return

        if (rotationMode.equals("Client", ignoreCase = true)) {
            val current = Rotation(player.rotationYaw, player.rotationPitch)
            val step = RotationUtils.move(current, Rotation(aimYaw, aimPitch), bowSmooth)
            player.rotationYaw = current.yaw + step.yaw
            player.rotationPitch = (current.pitch + step.pitch).coerceIn(-90.0f, 90.0f)
        } else {
            RotationManager.setRotations(
                Rotation(aimYaw, aimPitch),
                bowSmooth,
                RotationPriority.High,
                2
            )
        }
    }

    private data class BallisticResult(val pitch: Float, val ticks: Double)

    /**
     * Solves launch pitch for the 1.8.9 arrow physics (motion * 0.99, gravity 0.05 per tick).
     * Scans from steep down to up to find the low-arc bracket, then bisects on the cross-point offset.
     * @return pitch (degrees, negative = up) and fractional flight ticks
     */
    private fun solveBallistic(horizontal: Double, dy: Double, speed: Double): BallisticResult? {
        val boundary = simulateYOffset(MAX_PITCH, speed, horizontal)
        if (boundary != null && boundary.first - dy >= 0.0) {
            val error = abs(boundary.first - dy)
            return if (error <= ERROR_TOLERANCE) BallisticResult(MAX_PITCH, boundary.second) else null
        }

        var highPitch = MAX_PITCH
        var lowPitch = MAX_PITCH
        var lowSim: Pair<Double, Double>? = null
        var pitch = MAX_PITCH - SCAN_STEP
        while (pitch >= -MAX_PITCH) {
            val sim = simulateYOffset(pitch, speed, horizontal)
            if (sim != null && sim.first - dy >= 0.0) {
                lowPitch = pitch
                lowSim = sim
                break
            }
            highPitch = pitch
            pitch -= SCAN_STEP
        }
        val startSim = lowSim ?: return null

        var lo = lowPitch
        var hi = highPitch
        var best = BallisticResult(lo, startSim.second)
        var bestError = abs(startSim.first - dy)
        if (bestError <= ERROR_TOLERANCE) return best

        for (i in 0 until 28) {
            val mid = (lo + hi) * 0.5f
            if (mid == lo || mid == hi) break
            val sim = simulateYOffset(mid, speed, horizontal)
            if (sim == null) {
                hi = mid
                continue
            }
            val error = sim.first - dy
            val absError = abs(error)
            if (absError < bestError) {
                best = BallisticResult(mid, sim.second)
                bestError = absError
            }
            if (absError <= ERROR_TOLERANCE) return best
            if (error >= 0.0) lo = mid else hi = mid
        }
        return if (bestError <= FALLBACK_ERROR) best else null
    }

    private fun simulateYOffset(pitchDeg: Float, speed: Double, distance: Double): Pair<Double, Double>? {
        val rad = Math.toRadians(pitchDeg.toDouble())
        var vh = cos(rad) * speed
        var vy = -sin(rad) * speed
        if (vh < 1.0e-4) return null
        var traveled = 0.0
        var y = 0.0
        for (tick in 1..MAX_FLIGHT_TICKS) {
            val prevTraveled = traveled
            val prevY = y
            traveled += vh
            y += vy
            if (traveled >= distance) {
                val span = traveled - prevTraveled
                val t = if (span > 1.0e-9) (distance - prevTraveled) / span else 0.0
                return (prevY + (y - prevY) * t) to ((tick - 1) + t)
            }
            vh *= 0.99
            vy *= 0.99
            vy -= 0.05
        }
        return null
    }

    private fun findBestTarget(player: EntityPlayer): EntityLivingBase? {
        var best: EntityLivingBase? = null
        var bestScore = Double.MAX_VALUE
        val halfFov = bowFov.toFloat() / 2.0f
        val rangeSq = bowRange * bowRange
        val world = this.world ?: return null
        val eyeX = player.posX
        val eyeY = player.posY + player.eyeHeight
        val eyeZ = player.posZ

        for (candidate in world.loadedEntityList) {
            if (candidate !is EntityLivingBase) continue
            if (candidate === player) continue
            if (!candidate.isEntityAlive || candidate.isDead) continue
            if (!EntityUtils.isSelected(candidate, true)) continue

            val dx = candidate.posX - eyeX
            val dy = candidate.posY + candidate.eyeHeight - eyeY
            val dz = candidate.posZ - eyeZ
            val distSq = dx * dx + dy * dy + dz * dz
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

    private fun predictPosition(entity: Entity, ticks: Double): Vec3 {
        val motionX = entity.posX - entity.lastTickPosX
        val motionY = entity.posY - entity.lastTickPosY
        val motionZ = entity.posZ - entity.lastTickPosZ
        return Vec3(
            entity.posX + motionX * ticks,
            entity.posY + motionY * ticks,
            entity.posZ + motionZ * ticks
        )
    }

    private companion object {
        private const val ARROW_SIDE_OFFSET = 0.16
        private const val MAX_PITCH = 89.9f
        private const val SCAN_STEP = 1.0f
        private const val ERROR_TOLERANCE = 0.005
        private const val FALLBACK_ERROR = 0.05
        private const val MAX_FLIGHT_TICKS = 200
    }
}
