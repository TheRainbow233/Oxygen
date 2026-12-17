package org.oxygen.module.modules.movement

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.MotionEvent
import org.oxygen.event.events.MoveEvent
import org.oxygen.event.events.PacketEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.utils.Message
import org.oxygen.utils.MoveUtils
import org.oxygen.utils.PacketUtils
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.block.BlockGlass
import net.minecraft.network.play.client.C03PacketPlayer
import net.minecraft.network.play.server.S08PacketPlayerPosLook
import net.minecraft.potion.Potion
import net.minecraft.util.BlockPos
import net.minecraft.util.MathHelper
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@ModuleInfo(name = "Fly", category = Category.Movement)
class Fly: Module() {

    val mode by setting(
        ModeValue("Mode", "Vanilla", arrayOf("Vanilla", "OldHypixel", "OldHypixel2"))
    )

    private val hypixelSpeed by setting(
        NumberValue("Speed", 4.5, 1.0, 7.0, 0.1, visible = { isOldHypixel2() })
    )
    private val hypixelTimer by setting(
        NumberValue("Timer", 2.0, 1.0, 7.0, 0.1, visible = { isOldHypixel2() })
    )
    private val hypixelTimerDuration by setting(
        NumberValue("TimerDuration", 400.0, 0.0, 1000.0, 50.0, visible = { isOldHypixel2() })
    )
    private val hypixelDamage by setting(
        BooleanValue("Damage", true, visible = { isOldHypixel2() })
    )
    private val hypixelTimerBoost by setting(
        BooleanValue("TimerBoost", true, visible = { isOldHypixel2() })
    )
    private val hypixelBoost by setting(
        BooleanValue("Boost", true, visible = { isOldHypixel2() })
    )
    private val hypixelViewBob by setting(
        BooleanValue("ViewBob", false, visible = { isOldHypixel2() })
    )
    private val hypixelLagback by setting(
        BooleanValue("Lagback", true, visible = { isOldHypixel2() })
    )

    var hypixelCounter: Int = 0
    var hypixelCounter2: Int = 0

    var level = 0
    var counter = 0
    var moveSpeed: Double = 0.0
    var lastDist: Double = 0.0

    var b2 = false

    private var hypixelOldValue: Double = 0.0
    @JvmField
    var fastFlew: Int = 0
    private val hypixelTimerHelper = DelayTimer()

    private fun isOldHypixel(): Boolean = mode.equals("OldHypixel", ignoreCase = true)
    private fun isOldHypixel2(): Boolean = mode.equals("OldHypixel2", ignoreCase = true)

    override fun onEnable() {
        if (player == null)
            return
        if (isOldHypixel()) {
            damagePlayer(1)
            hypixelCounter = 0
            hypixelCounter2 = 1000
            mc.thePlayer.motionY = 0.42
        } else if (isOldHypixel2()) {
            enableOldHypixel2()
        }
        level = 1
        moveSpeed = 0.1
        lastDist = 0.0
        counter = 0
        b2 = true
    }

    private fun enableOldHypixel2() {
        val player = this.player ?: return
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
        val speedEffect = if (player.isPotionActive(Potion.moveSpeed))
            player.getActivePotionEffect(Potion.moveSpeed).amplifier + 1 else 0
        MoveUtils.setSpeed(MoveUtils.getBaseMovementSpeed() + speedEffect * 0.05)
        player.motionY = 0.42
        fastFlew = 25
        hypixelOldValue = 14.0 + hypixelSpeed
        if (hypixelTimerBoost) {
            mc.timer.timerSpeed = hypixelTimer.toFloat()
        }
        hypixelTimerHelper.reset()
    }

    private fun sendDamagePacket(x: Double, y: Double, z: Double, onGround: Boolean) {
        PacketUtils.sendPacketNoEvent(C03PacketPlayer.C04PacketPlayerPosition(x, y, z, onGround))
    }

    override fun onDisable() {
        if (isOldHypixel2() && player != null) {
            mc.thePlayer.motionX = 0.0
            mc.thePlayer.motionZ = 0.0
        }
        hypixelCounter = 0
        hypixelCounter2 = 100
        mc.timer.timerSpeed = 1.0f
        level = 1
        moveSpeed = 0.1
        b2 = false
        lastDist = 0.0
        counter = 0
    }

    fun damagePlayer(damage: Int) {
        var damage = damage
        if (damage < 1) {
            damage = 1
        }
        if (damage > MathHelper.floor_double(mc.thePlayer.maxHealth.toDouble()))
            damage = MathHelper.floor_double(mc.thePlayer.maxHealth.toDouble())
        val offset = 0.0625
        if (player != null && mc.netHandler != null && mc.thePlayer.onGround) {
            for (i in 0..((3 + damage) / offset).toInt()) { // TODO: teach rederpz (and myself) how math works
                mc.netHandler.addToSendQueue(
                    C03PacketPlayer.C04PacketPlayerPosition(mc.thePlayer.posX,
                    mc.thePlayer.posY + offset, mc.thePlayer.posZ, false))
                mc.netHandler.addToSendQueue(C03PacketPlayer.C04PacketPlayerPosition(mc.thePlayer.posX,
                    mc.thePlayer.posY, mc.thePlayer.posZ, i == ((3 + damage) / offset).toInt()))
            }
        }
    }

    @EventTarget
    fun onMotion(event: MotionEvent) {
        if (event.motionType == MotionEvent.MotionType.PRE) {
            if (mode.equals("Vanilla", ignoreCase = true)) {
                this.mc.thePlayer.motionY =
                    if (this.mc.thePlayer.movementInput.jump) 1.0 else (if (this.mc.thePlayer.movementInput.sneak) -1.0 else 0.0)
                if (MoveUtils.isMoving()) {
                    MoveUtils.setSpeed(1.0)
                } else {
                    MoveUtils.setSpeed(0.0)
                }
            } else if (isOldHypixel()) {
                ++counter
                if (mc.thePlayer.moveForward == 0f
                    && mc.thePlayer.moveStrafing == 0f
                ) {
                    mc.thePlayer.setPosition(
                        mc.thePlayer.posX + 1.0,
                        mc.thePlayer.posY + 1.0,
                        mc.thePlayer.posZ + 1.0
                    )
                    mc.thePlayer.setPosition(
                        mc.thePlayer.prevPosX,
                        mc.thePlayer.prevPosY,
                        mc.thePlayer.prevPosZ
                    )
                    mc.thePlayer.motionX = 0.0
                    mc.thePlayer.motionZ = 0.0
                }
                mc.thePlayer.motionY = 0.0
                if (mc.gameSettings.keyBindJump.pressed) mc.thePlayer.motionY += 0.5
                if (mc.gameSettings.keyBindSneak.pressed) mc.thePlayer.motionY -= 0.5
                if (counter !== 1 && counter === 2) {
                    mc.thePlayer.setPosition(
                        mc.thePlayer.posX,
                        mc.thePlayer.posY + 1.0E-10,
                        mc.thePlayer.posZ
                    )
                    counter = 0
                }
            } else if (isOldHypixel2()) {
                val player = mc.thePlayer
                ++fastFlew
                val blockUnder = mc.theWorld.getBlockState(
                    BlockPos(player.posX, player.posY - 0.2, player.posZ)
                ).block
                val nearGround = !mc.theWorld.getCollidingBoundingBoxes(
                    player, player.entityBoundingBox.offset(0.0, -1.0E-7, 0.0)
                ).isEmpty()
                if (!nearGround && !blockUnder.isFullBlock && blockUnder !is BlockGlass) {
                    player.motionY = 0.0
                    player.motionX = 0.0
                    player.motionZ = 0.0
                    if (hypixelViewBob) {
                        player.cameraYaw = 0.1f
                    }
                    val speedEffect = if (player.isPotionActive(Potion.moveSpeed))
                        player.getActivePotionEffect(Potion.moveSpeed).amplifier + 1 else 0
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
        if (event.motionType == MotionEvent.MotionType.POST) {
            if (isOldHypixel()) {
                val xDist = (mc.thePlayer.posX
                        - mc.thePlayer.prevPosX)
                val zDist = (mc.thePlayer.posZ
                        - mc.thePlayer.prevPosZ)
                lastDist = sqrt(xDist * xDist + zDist * zDist)
            }
        }
    }

    @EventTarget
    fun onMove(event: MoveEvent) {
        if (!isOldHypixel()) return
        var forward = mc.thePlayer.movementInput.moveForward
        var strafe = mc.thePlayer.movementInput.moveStrafe
        var yaw = mc.thePlayer.rotationYaw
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
            if (level != 1 || mc.thePlayer.moveForward == 0.0f
                && mc.thePlayer.moveStrafing == 0.0f
            ) {
                if (level == 2) {
                    level = 3
                    moveSpeed *= 2.1499999
                } else if (level == 3) {
                    level = 4
                    val difference: Double = ((if (mc.thePlayer.ticksExisted % 2 == 0) 0.0103 else 0.0123)
                            * (lastDist - MoveUtils.getBaseMovementSpeed()))
                    moveSpeed = lastDist - difference
                } else {
                    if (mc.theWorld
                            .getCollidingBoundingBoxes(
                                mc.thePlayer,
                                mc.thePlayer.entityBoundingBox.offset(
                                    0.0,
                                    mc.thePlayer.motionY, 0.0
                                )
                            ).isNotEmpty() || mc.thePlayer.isCollidedVertically
                    ) {
                        level = 1
                    }
                    moveSpeed = lastDist - lastDist / 159.0
                }
            } else {
                level = 2
                val boost = if (mc.thePlayer.isPotionActive(Potion.moveSpeed))
                    1.56
                else
                    2.034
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

    @EventTarget
    fun onPacket(event: PacketEvent) {
        if (event.packetType != PacketEvent.PacketType.Recieve) return
        val packet = event.packet as? S08PacketPlayerPosLook ?: return
        val player = this.player ?: return
        if (isOldHypixel2() && hypixelLagback) {
            Message.tellPlayer("Fly", "LagBack Checked")
            toggle = false
        }
    }
}
