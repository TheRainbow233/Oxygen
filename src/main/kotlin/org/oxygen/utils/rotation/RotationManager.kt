package org.oxygen.utils.rotation

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.event.EventPriority
import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.MotionEvent
import org.oxygen.event.events.PacketEvent
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.modules.client.Rotations
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.entity.Entity
import net.minecraft.network.play.client.C03PacketPlayer
import net.minecraft.util.MathHelper
import net.minecraft.util.MovingObjectPosition
import java.util.function.Predicate
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object RotationManager {

    private val mc = Minecraft.getMinecraft()
    private val random = java.util.Random()

    private val offset = Rotation(0f, 0f)

    @JvmField
    var rotations = Rotation(0f, 0f)

    @JvmField
    var lastRotations = Rotation(0f, 0f)

    @JvmField
    var targetRotations: Rotation? = null

    @JvmField
    var animationRotation: Rotation? = null

    @JvmField
    var lastAnimationRotation: Rotation? = null

    @Volatile
    var active = false
        private set

    private var rotationSpeed = 0.0

    private var raytrace: Predicate<Rotation>? = null

    private var randomAngle = 0f

    private var holdTicksLeft = 0

    private var priority = 0

    private var rotationRequest: Rotation? = null

    @Volatile
    private var lastSentYaw = Float.NaN

    @JvmStatic
    @JvmOverloads
    fun setRotations(rotation: Rotation?, speed: Double, priority: RotationPriority = RotationPriority.Medium, holdTicks: Int = 1) {
        request(rotation, speed, null, priority, holdTicks)
    }

    @JvmStatic
    @JvmOverloads
    fun setRotations(
        rotation: Rotation?,
        speed: Double,
        raytrace: Predicate<Rotation>?,
        priority: RotationPriority = RotationPriority.Medium,
        holdTicks: Int = 1
    ) {
        request(rotation, speed, raytrace, priority, holdTicks)
    }

    @JvmStatic
    fun release() {
        active = false
        priority = 0
        holdTicksLeft = 0
        targetRotations = null
        rotationRequest = null
        raytrace = null
    }

    @JvmStatic
    fun getRotation(): Rotation {
        val player = MinecraftWrapper.player ?: return Rotation(0f, 0f)
        return if (active) rotations else Rotation(player.rotationYaw, player.rotationPitch)
    }

    @JvmStatic
    fun getLastRotation(): Rotation = lastRotations

    @JvmStatic
    fun getAnimationRotation(): Rotation? = animationRotation

    @JvmStatic
    fun getLastAnimationRotation(): Rotation? = lastAnimationRotation

    @JvmStatic
    fun getInterpolatedPitch(partialTicks: Float): Float {
        val anim = animationRotation ?: return rotations.pitch
        val last = lastAnimationRotation ?: return anim.pitch
        val t = partialTicks.coerceIn(0.0f, 1.0f)
        return last.pitch + (anim.pitch - last.pitch) * t
    }

    @JvmStatic
    fun getHitResult(): MovingObjectPosition? = mc.objectMouseOver

    @JvmStatic
    fun isActive(): Boolean = active

    @JvmStatic
    fun moveFixYaw(entity: Entity): Float {
        val player = MinecraftWrapper.player ?: return entity.rotationYaw
        if (entity !== player) return entity.rotationYaw
        if (!active || !Rotations.movementFix) return entity.rotationYaw
        return rotations.yaw
    }

    @JvmStatic
    fun remapMovementInput() {
        val player = MinecraftWrapper.player ?: return
        if (!active || !Rotations.movementFix) return
        val input = player.movementInput ?: return

        val forward = input.moveForward
        val strafe = input.moveStrafe
        if (forward == 0.0f && strafe == 0.0f) return

        val target = MathHelper.wrapAngleTo180_float(moveYaw(player.rotationYaw, forward, strafe))
        val speed = maxOf(abs(forward), abs(strafe))

        var best = Float.MAX_VALUE
        var bestForward = forward
        var bestStrafe = strafe
        var f = -1
        while (f <= 1) {
            var s = -1
            while (s <= 1) {
                if (f != 0 || s != 0) {
                    val yaw = MathHelper.wrapAngleTo180_float(moveYaw(rotations.yaw, f.toFloat(), s.toFloat()))
                    val diff = abs(MathHelper.wrapAngleTo180_float(target - yaw))
                    if (diff < best) {
                        best = diff
                        bestForward = f.toFloat()
                        bestStrafe = s.toFloat()
                    }
                }
                s++
            }
            f++
        }

        input.moveForward = bestForward * speed
        input.moveStrafe = bestStrafe * speed
    }

    private fun moveYaw(yaw: Float, forward: Float, strafe: Float): Float {
        var result = yaw
        var factor = 1.0f
        if (forward < 0.0f) {
            result += 180.0f
            factor = -0.5f
        } else if (forward > 0.0f) {
            factor = 0.5f
        }
        if (strafe > 0.0f) {
            result -= 90.0f * factor
        } else if (strafe < 0.0f) {
            result += 90.0f * factor
        }
        return result
    }

    @EventTarget(priority = EventPriority.HIGH)
    fun onUpdate(event: UpdateEvent) {
        val player = mc.thePlayer
        if (player == null || !MinecraftWrapper.isInWorld) {
            resetState()
            return
        }

        val hadRequest = rotationRequest != null
        rotationRequest = null

        if (!active || targetRotations == null) {
            rotations = Rotation(player.rotationYaw, player.rotationPitch)
            lastRotations = rotations
            lastAnimationRotation = animationRotation
            animationRotation = Rotation(player.rotationYaw, player.rotationPitch)
            targetRotations = null
            return
        }

        if (holdTicksLeft > 0) {
            holdTicksLeft--
        }
        val returning = !hadRequest && holdTicksLeft <= 0
        if (returning) {
            targetRotations = Rotation(player.rotationYaw, player.rotationPitch)
        }

        lastRotations = rotations
        smooth()
        raytrace = null
        lastAnimationRotation = animationRotation
        animationRotation = Rotation(rotations.yaw, rotations.pitch)

        if (returning
            && abs(MathHelper.wrapAngleTo180_float(rotations.yaw - player.rotationYaw)) < 1.0f
            && abs(rotations.pitch - player.rotationPitch) < 1.0f
        ) {
            active = false
            priority = 0
            holdTicksLeft = 0
            targetRotations = null
            correctDisabledRotations(player)
        }
    }

    @EventTarget(priority = EventPriority.LOW)
    fun onMotion(event: MotionEvent) {
        if (event.motionType != MotionEvent.MotionType.PRE) return

        if (active && targetRotations != null) {
            val yaw = continuousYaw(rotations.yaw, lastSentYaw)
            val pitch = rotations.pitch.coerceIn(-90.0f, 90.0f)
            if (!yaw.isNaN() && !pitch.isNaN()) {
                rotations = Rotation(yaw, pitch)
                event.yaw = yaw
                event.pitch = pitch
            }
        } else {
            event.yaw = continuousYaw(event.yaw, lastSentYaw)
        }

        lastSentYaw = event.yaw
        publishServerRotation(event.yaw, event.pitch)

        updateRenderRotation()
    }

    private fun updateRenderRotation() {
        val player = MinecraftWrapper.player ?: return
        if (!active) return
        val anim = animationRotation ?: return
        val yaw = MathHelper.wrapAngleTo180_float(anim.yaw)

        if (Rotations.headValue) {
            player.rotationYawHead = yaw
        }
        if (!Rotations.bodyValue) return

        if (Rotations.fullBodyValue) {
            player.renderYawOffset = yaw
            return
        }

        val current = player.renderYawOffset
        var next = current + MathHelper.wrapAngleTo180_float(yaw - current) * 0.3f
        val gap = MathHelper.wrapAngleTo180_float(yaw - next).coerceIn(-75.0f, 75.0f)
        next = yaw - gap
        if (gap * gap > 2500.0f) {
            next += gap * 0.2f
        }
        player.renderYawOffset = next
    }

    @EventTarget
    fun onPacket(event: PacketEvent) {
        if (event.packetType != PacketEvent.PacketType.Send) return
        if (!active) return
        val packet = event.packet as? C03PacketPlayer ?: return
        if (!packet.rotating) return
        val yaw = continuousYaw(rotations.yaw, lastSentYaw)
        val pitch = rotations.pitch.coerceIn(-90.0f, 90.0f)
        if (yaw.isNaN() || pitch.isNaN()) return
        packet.yaw = yaw
        packet.pitch = pitch
    }

    private fun request(
        rotation: Rotation?,
        speed: Double,
        raytrace: Predicate<Rotation>?,
        priority: RotationPriority,
        holdTicks: Int
    ): Boolean {
        if (rotation == null) return false
        if (rotation.yaw.isNaN() || rotation.pitch.isNaN()) return false
        if (rotation.pitch > 90.0f || rotation.pitch < -90.0f) return false
        if (active && priority.priority < this.priority) return false

        if (!active) {
            val player = mc.thePlayer
            val current = Rotation(
                continuousYaw(player?.rotationYaw ?: 0.0f, lastSentYaw),
                player?.rotationPitch ?: 0.0f
            )
            rotations = current
            lastRotations = current
        }

        this.targetRotations = rotation
        this.rotationRequest = rotation
        this.rotationSpeed = speed
        this.raytrace = raytrace
        this.priority = priority.priority
        this.holdTicksLeft = holdTicks.coerceAtLeast(1)
        this.active = true
        return true
    }

    private fun smooth() {
        val target = targetRotations!!
        rotations = RotationUtils.smooth(target, rotationSpeed + random.nextDouble())

        if (Rotations.modifyCrosshair) {
            refreshCrosshair()
        }
    }

    private fun refreshCrosshair() {
        val player = MinecraftWrapper.player ?: return
        val world = MinecraftWrapper.world ?: return
        val eye = player.getPositionEyes(1.0f)
        val look = RotationUtils.getVectorForRotation(rotations)
        val reach = mc.playerController.blockReachDistance.toDouble()
        val end = eye.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)

        var result: MovingObjectPosition? = world.rayTraceBlocks(eye, end, false, false, true)
        var nearest = if (result != null && result.hitVec != null) eye.distanceTo(result.hitVec) else reach
        var pointed: Entity? = null

        val border = player.getCollisionBorderSize().toDouble()
        val search = player.entityBoundingBox
            .addCoord(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)
            .expand(border, border, border)
        for (candidate in world.getEntitiesWithinAABBExcludingEntity(player, search)) {
            if (!candidate.canBeCollidedWith()) continue
            val box = candidate.entityBoundingBox.expand(border, border, border)
            val intercept = box.calculateIntercept(eye, end) ?: continue
            val dist = eye.distanceTo(intercept.hitVec)
            if (dist < nearest) {
                nearest = dist
                pointed = candidate
                result = MovingObjectPosition(candidate, intercept.hitVec)
            }
        }

        mc.pointedEntity = pointed
        mc.objectMouseOver = result
    }

    private fun publishServerRotation(yaw: Float, pitch: Float) {
        RotationUtils.serverRotation = Rotation(yaw, pitch.coerceIn(-90.0f, 90.0f))
    }

    private fun continuousYaw(yaw: Float, reference: Float): Float {
        if (yaw.isNaN() || reference.isNaN()) return yaw
        return yaw + 360.0f * ((reference - yaw) / 360.0f).roundToInt()
    }

    private fun correctDisabledRotations(player: EntityPlayerSP) {
        val playerRotation = Rotation(player.rotationYaw, player.rotationPitch)
        val fixed = RotationUtils.applySensitivityPatch(playerRotation, lastRotations)
        val fixedYaw = fixed.yaw + MathHelper.wrapAngleTo180_float(player.rotationYaw - fixed.yaw)
        player.rotationYaw = fixedYaw
    }

    private fun resetState() {
        rotations = Rotation(0f, 0f)
        lastRotations = Rotation(0f, 0f)
        targetRotations = null
        animationRotation = null
        lastAnimationRotation = null
        active = false
        priority = 0
        holdTicksLeft = 0
        lastSentYaw = Float.NaN
        raytrace = null
        randomAngle = 0f
        rotationRequest = null
        offset.set(0f, 0f)
    }
}
