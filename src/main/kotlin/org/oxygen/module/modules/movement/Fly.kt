package org.oxygen.module.modules.movement

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.MotionEvent
import org.oxygen.event.events.MoveEvent
import org.oxygen.event.events.PacketEvent
import org.oxygen.event.events.UpdateEvent
import org.oxygen.injection.interfaces.INetworkManager
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.SubMode
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.MoveUtils
import org.oxygen.utils.PacketUtils
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.block.BlockGlass
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.network.Packet
import net.minecraft.network.play.client.C03PacketPlayer
import net.minecraft.network.play.server.S08PacketPlayerPosLook
import net.minecraft.network.play.server.S12PacketEntityVelocity
import net.minecraft.potion.Potion
import net.minecraft.util.BlockPos
import net.minecraft.util.MathHelper
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@ModuleInfo(name = "Fly", category = Category.Movement)
class Fly : Module() {

    private val vanillaMode = VanillaMode()
    private val oldHypixelMode = OldHypixelMode()
    private val oldHypixel2Mode = OldHypixel2Mode()
    private val rewoundMode = RewoundMode()
    private val rewoundSetbackMode = RewoundSetbackMode()

    init {
        setSubModes(
            "Vanilla",
            arrayOf(vanillaMode, oldHypixelMode, oldHypixel2Mode, rewoundMode, rewoundSetbackMode)
        )
    }
}

private class VanillaMode : SubMode("Vanilla") {

    @EventTarget
    fun onMotion(event: MotionEvent) {
        if (event.motionType != MotionEvent.MotionType.PRE) return
        val player = mc.thePlayer ?: return
        player.motionY = when {
            player.movementInput.jump -> 1.0
            player.movementInput.sneak -> -1.0
            else -> 0.0
        }
        if (MoveUtils.isMoving()) {
            MoveUtils.setSpeed(1.0)
        } else {
            MoveUtils.setSpeed(0.0)
        }
    }
}

private class OldHypixelMode : SubMode("OldHypixel") {

    private var counter = 0
    private var b2 = false
    private var level = 0
    private var moveSpeed = 0.0
    private var lastDist = 0.0

    override fun onEnable() {
        val player = player ?: return
        damagePlayer(1)
        player.motionY = 0.42
        counter = 0
        level = 1
        moveSpeed = 0.1
        lastDist = 0.0
        b2 = true
    }

    override fun onDisable() {
        counter = 0
        level = 1
        moveSpeed = 0.1
        lastDist = 0.0
        b2 = false
    }

    private fun damagePlayer(damage: Int) {
        var damage = damage
        if (damage < 1) {
            damage = 1
        }
        if (damage > MathHelper.floor_double(mc.thePlayer.maxHealth.toDouble())) {
            damage = MathHelper.floor_double(mc.thePlayer.maxHealth.toDouble())
        }
        val offset = 0.0625
        if (player != null && mc.netHandler != null && mc.thePlayer.onGround) {
            for (i in 0..((3 + damage) / offset).toInt()) {
                mc.netHandler.addToSendQueue(
                    C03PacketPlayer.C04PacketPlayerPosition(
                        mc.thePlayer.posX,
                        mc.thePlayer.posY + offset,
                        mc.thePlayer.posZ,
                        false
                    )
                )
                mc.netHandler.addToSendQueue(
                    C03PacketPlayer.C04PacketPlayerPosition(
                        mc.thePlayer.posX,
                        mc.thePlayer.posY,
                        mc.thePlayer.posZ,
                        i == ((3 + damage) / offset).toInt()
                    )
                )
            }
        }
    }

    @EventTarget
    fun onMotion(event: MotionEvent) {
        val player = mc.thePlayer ?: return
        if (event.motionType == MotionEvent.MotionType.PRE) {
            ++counter
            if (player.moveForward == 0f && player.moveStrafing == 0f) {
                player.setPosition(player.posX + 1.0, player.posY + 1.0, player.posZ + 1.0)
                player.setPosition(player.prevPosX, player.prevPosY, player.prevPosZ)
                player.motionX = 0.0
                player.motionZ = 0.0
            }
            player.motionY = 0.0
            if (mc.gameSettings.keyBindJump.pressed) player.motionY += 0.5
            if (mc.gameSettings.keyBindSneak.pressed) player.motionY -= 0.5
            if (counter !== 1 && counter === 2) {
                player.setPosition(player.posX, player.posY + 1.0E-10, player.posZ)
                counter = 0
            }
        } else if (event.motionType == MotionEvent.MotionType.POST) {
            val xDist = player.posX - player.prevPosX
            val zDist = player.posZ - player.prevPosZ
            lastDist = sqrt(xDist * xDist + zDist * zDist)
        }
    }

    @EventTarget
    fun onMove(event: MoveEvent) {
        val player = mc.thePlayer ?: return
        var forward = player.movementInput.moveForward
        var strafe = player.movementInput.moveStrafe
        var yaw = player.rotationYaw
        val mx = cos(Math.toRadians((yaw + 90.0f).toDouble()))
        val mz = sin(Math.toRadians((yaw + 90.0f).toDouble()))

        if (forward == 0.0f && strafe == 0.0f) {
            event.x = 0.0
            event.z = 0.0
        } else if (forward != 0.0f) {
            if (strafe >= 1.0f) {
                yaw += (if (forward > 0.0f) -45 else 45).toFloat()
                strafe = 0.0f
            } else if (strafe <= -1.0f) {
                yaw += (if (forward > 0.0f) 45 else -45).toFloat()
                strafe = 0.0f
            }
            if (forward > 0.0f) {
                forward = 1.0f
            } else if (forward < 0.0f) {
                forward = -1.0f
            }
        }

        if (b2) {
            if (level != 1 || player.moveForward == 0.0f && player.moveStrafing == 0.0f) {
                if (level == 2) {
                    level = 3
                    moveSpeed *= 2.1499999
                } else if (level == 3) {
                    level = 4
                    val difference = ((if (player.ticksExisted % 2 == 0) 0.0103 else 0.0123)
                            * (lastDist - MoveUtils.getBaseMovementSpeed()))
                    moveSpeed = lastDist - difference
                } else {
                    if (mc.theWorld.getCollidingBoundingBoxes(
                            player,
                            player.entityBoundingBox.offset(0.0, player.motionY, 0.0)
                        ).isNotEmpty() || player.isCollidedVertically
                    ) {
                        level = 1
                    }
                    moveSpeed = lastDist - lastDist / 159.0
                }
            } else {
                level = 2
                val boost = if (player.isPotionActive(Potion.moveSpeed)) 1.56 else 2.034
                moveSpeed = boost * MoveUtils.getBaseMovementSpeed()
            }
            moveSpeed = moveSpeed.coerceAtLeast(MoveUtils.getBaseMovementSpeed())

            event.x = forward.toDouble() * moveSpeed * mx + strafe.toDouble() * moveSpeed * mz
            event.z = forward.toDouble() * moveSpeed * mz - strafe.toDouble() * moveSpeed * mx
            if (forward == 0.0f && strafe == 0.0f) {
                event.x = 0.0
                event.z = 0.0
            }
        }
    }
}

private class OldHypixel2Mode : SubMode("OldHypixel2") {

    private val hypixelSpeed by setting(NumberValue("Speed", 4.5, 1.0, 7.0, 0.1))
    private val hypixelTimer by setting(NumberValue("Timer", 2.0, 1.0, 7.0, 0.1))
    private val hypixelTimerDuration by setting(NumberValue("TimerDuration", 400.0, 0.0, 1000.0, 50.0))
    private val hypixelDamage by setting(BooleanValue("Damage", true))
    private val hypixelTimerBoost by setting(BooleanValue("TimerBoost", true))
    private val hypixelBoost by setting(BooleanValue("Boost", true))
    private val hypixelViewBob by setting(BooleanValue("ViewBob", false))

    private var fastFlew = 0
    private var hypixelOldValue = 0.0
    private var counter = 0
    private val hypixelTimerHelper = DelayTimer()

    override fun onEnable() {
        val player = player ?: return
        if (hypixelDamage) {
            val x = player.posX
            val y = player.posY
            val z = player.posZ
            repeat(49) {
                sendDamagePacket(x, y + 0.0514865, z, false)
                sendDamagePacket(x, y + 0.0618865, z, false)
                sendDamagePacket(x, y + 1.0E-12, z, false)
            }
            sendDamagePacket(x, y, z, true)
        }
        val speedEffect = if (player.isPotionActive(Potion.moveSpeed)) {
            player.getActivePotionEffect(Potion.moveSpeed).amplifier + 1
        } else 0
        MoveUtils.setSpeed(MoveUtils.getBaseMovementSpeed() + speedEffect * 0.05)
        player.motionY = 0.42
        fastFlew = 25
        hypixelOldValue = 14.0 + hypixelSpeed
        if (hypixelTimerBoost) {
            mc.timer.timerSpeed = hypixelTimer.toFloat()
        }
        hypixelTimerHelper.reset()
        counter = 0
    }

    override fun onDisable() {
        val player = player
        if (player != null) {
            player.motionX = 0.0
            player.motionZ = 0.0
        }
        mc.timer.timerSpeed = 1.0f
        fastFlew = 0
        hypixelOldValue = 0.0
        counter = 0
    }

    private fun sendDamagePacket(x: Double, y: Double, z: Double, onGround: Boolean) {
        PacketUtils.sendPacketNoEvent(C03PacketPlayer.C04PacketPlayerPosition(x, y, z, onGround))
    }

    @EventTarget
    fun onMotion(event: MotionEvent) {
        if (event.motionType != MotionEvent.MotionType.PRE) return
        val player = mc.thePlayer ?: return
        ++fastFlew
        val blockUnder = mc.theWorld.getBlockState(
            BlockPos(player.posX, player.posY - 0.2, player.posZ)
        ).block
        val nearGround = mc.theWorld.getCollidingBoundingBoxes(
            player,
            player.entityBoundingBox.offset(0.0, -1.0E-7, 0.0)
        ).isNotEmpty()
        if (!nearGround && !blockUnder.isFullBlock && blockUnder !is BlockGlass) {
            player.motionY = 0.0
            player.motionX = 0.0
            player.motionZ = 0.0
            if (hypixelViewBob) {
                player.cameraYaw = 0.1f
            }
            val speedEffect = if (player.isPotionActive(Potion.moveSpeed)) {
                player.getActivePotionEffect(Potion.moveSpeed).amplifier + 1
            } else 0
            var speed = 0.29 + speedEffect * 0.06
            if (hypixelOldValue > 0.0) {
                if ((player.moveForward == 0.0f && player.moveStrafing == 0.0f) ||
                    player.isCollidedHorizontally
                ) {
                    hypixelOldValue = 0.0
                }
                speed += hypixelOldValue / 18.0
                hypixelOldValue -= 0.165 + speedEffect * 0.006
            }
            if (hypixelBoost) {
                MoveUtils.setSpeed(speed)
            } else {
                MoveUtils.setSpeed(MoveUtils.getBaseMovementSpeed())
            }
            player.jumpMovementFactor = 0.0f
            player.onGround = false
            when (++counter) {
                1 -> player.setPosition(player.posX, player.posY + 1.0E-12, player.posZ)
                2 -> player.setPosition(player.posX, player.posY - 1.0E-12, player.posZ)
                3 -> {
                    player.setPosition(player.posX, player.posY + 1.0E-12, player.posZ)
                    counter = 0
                }
            }
            if (hypixelTimerHelper.hasPassed(hypixelTimerDuration)) {
                mc.timer.timerSpeed = 1.0f
            }
        }
    }
}

private abstract class RewoundSubMode(name: String) : SubMode(name) {

    protected fun ncpBaseMoveSpeed(base: Double = 0.2873): Double {
        val player = mc.thePlayer ?: return base
        val speedLevel = if (player.isPotionActive(Potion.moveSpeed)) {
            player.getActivePotionEffect(Potion.moveSpeed).amplifier + 1
        } else 0
        val slowLevel = if (player.isPotionActive(Potion.moveSlowdown)) {
            player.getActivePotionEffect(Potion.moveSlowdown).amplifier + 1
        } else 0
        return base * (1.0 + 0.2 * speedLevel) / (1.0 + 0.2 * slowLevel)
    }

    protected fun isGroundWithin(distance: Double): Boolean {
        val player = mc.thePlayer ?: return false
        return mc.theWorld.getCollidingBoundingBoxes(
            player,
            player.entityBoundingBox.offset(0.0, -distance, 0.0)
        ).isNotEmpty()
    }

    protected fun applyStrafeMove(event: MoveEvent, speed: Double, y: Double) {
        val player = mc.thePlayer ?: return
        if (MoveUtils.isMoving()) {
            val direction = MoveUtils.getDirection2().toDouble()
            event.x = -sin(direction) * speed
            event.z = cos(direction) * speed
        } else {
            event.x = 0.0
            event.z = 0.0
        }
        event.y = y
        player.motionX = event.x
        player.motionZ = event.z
    }

    protected fun sendSilentPacket(packet: Packet<*>) {
        val network = mc.netHandler.networkManager
        if (network is INetworkManager) {
            network.sendPacketNoEvent(packet)
        } else {
            mc.netHandler.addToSendQueue(packet)
        }
    }
}

private class RewoundMode : RewoundSubMode("Rewound") {

    private val rewoundSpeed by setting(NumberValue("RewoundSpeed", 4.2, 3.5, 5.5, 0.05))
    private val rewoundDecay by setting(NumberValue("RewoundDecay", 159.0, 159.0, 600.0, 1.0))
    private val rewoundBoostTimer by setting(NumberValue("RewoundBoostTimer", 2.0, 1.0, 3.5, 0.1))
    private val rewoundBoostTicks by setting(NumberValue("RewoundBoostTicks", 15.0, 1.0, 40.0, 1.0))
    private val rewoundTimer by setting(BooleanValue("RewoundTimer", false))

    @Volatile
    private var moveSpeed: Double = 0.0
    private var motionY: Double? = null
    @Volatile
    private var boostTick: Int = Int.MAX_VALUE
    private var stage: Int = STAGE_IDLE

    override fun onEnable() {
        if (player == null) return
        resetState()
        mc.timer.timerSpeed = 1.0f
        stage = STAGE_START
    }

    override fun onDisable() {
        if (player != null) {
            mc.thePlayer.motionX = 0.0
            mc.thePlayer.motionZ = 0.0
        }
        resetState()
        mc.timer.timerSpeed = 1.0f
    }

    private fun resetState() {
        moveSpeed = 0.0
        motionY = null
        boostTick = Int.MAX_VALUE
        stage = STAGE_IDLE
    }

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        val player = mc.thePlayer ?: return
        when (stage) {
            STAGE_START -> {
                if (player.onGround) {
                    selfDamage(player)
                    stage = STAGE_WAIT1
                } else {
                    initFly()
                }
            }
            STAGE_WAIT1 -> {
                moveSpeed = ncpBaseMoveSpeed(0.3)
                stage = STAGE_WAIT2
            }
            STAGE_WAIT2 -> {
                moveSpeed = currentSpeed(player) * 2.149
                motionY = 0.3999
                stage = STAGE_WAIT3
            }
            STAGE_WAIT3 -> initFly()
            STAGE_FLY -> {
                val current = currentSpeed(player)
                moveSpeed = current - current / rewoundDecay
                motionY = 0.0
                if (!isGroundWithin(1.0e-4)) {
                    player.setPosition(player.posX, player.posY - 1.0e-14, player.posZ)
                }
                requestTimer()
            }
        }
    }

    private fun initFly() {
        moveSpeed = ncpBaseMoveSpeed() * rewoundSpeed
        boostTick = 0
        stage = STAGE_FLY
        requestTimer()
    }

    private fun currentSpeed(player: EntityPlayerSP): Double {
        return if (player.isCollidedHorizontally || !MoveUtils.isMoving()) {
            ncpBaseMoveSpeed()
        } else {
            moveSpeed
        }
    }

    private fun requestTimer() {
        val normal = if (rewoundTimer) 1.0766f else 1.0f
        val boost = rewoundBoostTimer.toFloat()
        val ticks = rewoundBoostTicks.toInt().coerceAtLeast(1)
        val speed = if (boostTick < ticks && boost > normal) {
            boost - (boost - normal) * boostTick.toFloat() / ticks.toFloat()
        } else {
            normal
        }
        if (boostTick < Int.MAX_VALUE) {
            boostTick++
        }
        mc.timer.timerSpeed = speed
    }

    private fun selfDamage(player: EntityPlayerSP) {
        val offset = 0.425
        val iterations = ceil(3.0 / offset).toInt()
        val x = player.posX
        val y = player.posY
        val z = player.posZ
        for (i in 0..iterations) {
            sendSilentPacket(C03PacketPlayer.C04PacketPlayerPosition(x, y + offset, z, false))
            sendSilentPacket(C03PacketPlayer.C04PacketPlayerPosition(x, y, z, i == iterations))
        }
    }

    @EventTarget
    fun onPacket(event: PacketEvent) {
        if (event.packetType != PacketEvent.PacketType.Recieve) return
        when (val packet = event.packet) {
            is S12PacketEntityVelocity -> {
                if (packet.entityID == mc.thePlayer?.entityId) {
                    event.isCancelled = true
                }
            }
            is S08PacketPlayerPosLook -> {
                moveSpeed = ncpBaseMoveSpeed()
                boostTick = Int.MAX_VALUE
            }
        }
    }

    @EventTarget
    fun onMove(event: MoveEvent) {
        val player = mc.thePlayer ?: return
        val customY = motionY
        val y = if (customY != null) {
            motionY = null
            player.motionY = customY
            customY
        } else {
            event.y
        }
        val speed = moveSpeed.coerceAtLeast(ncpBaseMoveSpeed())
        applyStrafeMove(event, speed, y)
    }

    private companion object {
        private const val STAGE_IDLE = 0
        private const val STAGE_START = 1
        private const val STAGE_WAIT1 = 2
        private const val STAGE_WAIT2 = 3
        private const val STAGE_WAIT3 = 4
        private const val STAGE_FLY = 5
    }
}

private class RewoundSetbackMode : RewoundSubMode("RewoundSetback") {

    private val setbackSpeed by setting(NumberValue("RewoundSetbackSpeed", 1.0, 0.1, 5.0, 0.1))
    private val setbackDuration by setting(NumberValue("RewoundSetbackDuration", 3000.0, 500.0, 10000.0, 100.0))
    private val setbackTimer by setting(NumberValue("RewoundSetbackTimer", 2.0, 1.0, 5.0, 0.1))

    @Volatile
    private var stage: Int = STAGE_JUMP
    private var airTicks: Int = 0
    @Volatile
    private var flyStart: Long = 0L

    override fun onEnable() {
        if (player == null) return
        resetState()
        mc.timer.timerSpeed = 1.0f
        stage = STAGE_JUMP
    }

    override fun onDisable() {
        if (player != null) {
            mc.thePlayer.motionX = 0.0
            mc.thePlayer.motionZ = 0.0
        }
        resetState()
        mc.timer.timerSpeed = 1.0f
    }

    private fun resetState() {
        stage = STAGE_JUMP
        airTicks = 0
        flyStart = 0L
    }

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        val player = mc.thePlayer ?: return
        if (player.onGround) {
            airTicks = 0
        } else {
            airTicks++
        }
        when (stage) {
            STAGE_JUMP -> {
                if (player.onGround) {
                    player.jump()
                } else if (airTicks >= 3) {
                    stage = STAGE_FREEZE
                    player.motionX = 0.0
                    player.motionY = 0.0
                    player.motionZ = 0.0
                }
            }
            STAGE_FREEZE -> {
                player.motionX = 0.0
                player.motionY = 0.0
                player.motionZ = 0.0
            }
            STAGE_FLY -> {
                val elapsed = System.currentTimeMillis() - flyStart
                if (flyStart > 0L && elapsed >= setbackDuration.toLong()) {
                    owner.toggle = false
                    return
                }
                mc.timer.timerSpeed = setbackTimer.toFloat()
                player.motionX = 0.0
                player.motionY = 0.0
                player.motionZ = 0.0
            }
        }
    }

    @EventTarget
    fun onPacket(event: PacketEvent) {
        if (stage != STAGE_FREEZE) return
        if (event.packetType == PacketEvent.PacketType.Send) {
            if (event.packet is C03PacketPlayer) {
                event.isCancelled = true
            }
        } else if (event.packet is S08PacketPlayerPosLook) {
            flyStart = System.currentTimeMillis()
            stage = STAGE_FLY
        }
    }

    @EventTarget
    fun onMove(event: MoveEvent) {
        val player = mc.thePlayer ?: return
        when (stage) {
            STAGE_JUMP -> return
            STAGE_FREEZE -> {
                event.x = 0.0
                event.y = 0.0
                event.z = 0.0
                player.motionX = 0.0
                player.motionY = 0.0
                player.motionZ = 0.0
            }
            STAGE_FLY -> {
                val speed = setbackSpeed
                val jump = mc.gameSettings.keyBindJump.isKeyDown
                val sneak = mc.gameSettings.keyBindSneak.isKeyDown
                val y = when {
                    jump && !sneak -> speed
                    sneak && !jump -> -speed
                    else -> 0.0
                }
                applyStrafeMove(event, speed, y)
                player.motionY = 0.0
            }
        }
    }

    private companion object {
        private const val STAGE_JUMP = 0
        private const val STAGE_FREEZE = 1
        private const val STAGE_FLY = 2
    }
}
