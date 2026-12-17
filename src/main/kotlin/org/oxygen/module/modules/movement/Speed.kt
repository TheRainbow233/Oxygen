package org.oxygen.module.modules.movement

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.MotionEvent
import org.oxygen.event.events.MoveEvent
import org.oxygen.injection.interfaces.IEntityPlayerSP
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.ModeValue
import org.oxygen.utils.PlayerUtils
import org.oxygen.utils.other.MathUtils
import net.minecraft.potion.Potion
import net.minecraft.util.MathHelper
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

@ModuleInfo(name = "Speed", category = Category.Movement)
class Speed : Module() {

    private val modeValue by setting(ModeValue("Mode", "NCPBhop", arrayOf("NCPBhop")))

    private var lastDist = 0.0
    private var stage = 0
    private var moveSpeed = 0.0
    private val boostSpeed = 2.1
    private var currentYaw = 0f

    override fun onEnable() {
        super.onEnable()

        mc.timer.timerSpeed = 1f
        this.lastDist = 0.0
        this.stage = 2
        this.moveSpeed = 0.0
        this.currentYaw = mc.thePlayer?.rotationYaw ?: 0f
    }

    override fun onDisable() {
        super.onDisable()

        mc.timer.timerSpeed = 1f
        this.moveSpeed = this.baseMoveSpeed()
    }

    @EventTarget
    fun onEvent(event: MotionEvent) {
        if (event.motionType == MotionEvent.MotionType.POST) {
            if (this.mc.thePlayer.isInWater || this.mc.thePlayer.isInLava) {
                mc.timer.timerSpeed = 1.0f
                this.lastDist = 0.0
                return
            }

            val movementInput = mc.thePlayer.posX - mc.thePlayer.prevPosX
            val strafe = mc.thePlayer.posZ - mc.thePlayer.prevPosZ
            this.lastDist = sqrt(movementInput * movementInput + strafe * strafe)
        }
    }

    @EventTarget
    fun onEvent(em: MoveEvent) {
        if (modeValue.equals("NCPBhop", ignoreCase = true)) {
            if (this.mc.thePlayer.isInWater || this.mc.thePlayer.isInLava || this.mc.thePlayer.capabilities.isFlying) {
                mc.timer.timerSpeed = 1f
                return
            }

            if (this.mc.thePlayer.onGround && this.mc.thePlayer.isCollidedVertically) {
                moveSpeed = PlayerUtils.getBaseMoveSpeed()
                this.stage = 2
                mc.timer.timerSpeed = 1f
            }

            if (MathUtils.round(
                    this.mc.thePlayer.posY - (this.mc.thePlayer.posY.toInt()).toDouble(),
                    3
                ) == MathUtils.round(0.138, 3)
            ) {
                --mc.thePlayer.motionY
                em.y -= 0.0931
                mc.thePlayer.posY -= 0.0931
            }

            if (this.stage != 2 || this.mc.thePlayer.moveForward == 0.0f && this.mc.thePlayer.moveStrafing == 0.0f) {
                if (this.stage == 3) {
                    val forward = 0.66 * (this.lastDist - this.baseMoveSpeed())
                    this.moveSpeed = this.lastDist - forward

                    if (this.moveSpeed < 0.3) this.moveSpeed = 0.3
                } else {
                    if (this.mc.theWorld.getCollidingBoundingBoxes(
                            this.mc.thePlayer,
                            this.mc.thePlayer.getEntityBoundingBox().offset(0.0, this.mc.thePlayer.motionY, 0.0)
                        ).isNotEmpty() || this.mc.thePlayer.onGround
                    ) {
                        this.stage = if (PlayerUtils.isMoving()) 1 else 0
                    }

                    this.moveSpeed = this.lastDist - this.lastDist / 159.0
                }
            } else if (this.mc.thePlayer.onGround && this.mc.thePlayer.isCollidedVertically) {
                this.mc.thePlayer.motionY = 0.415
                em.y = this.mc.thePlayer.motionY
                this.moveSpeed *= 1.9
                mc.timer.timerSpeed = 1.08f
            }

            this.moveSpeed = max(this.moveSpeed, this.baseMoveSpeed())
            val ts = Oxygen.moduleManager.getModule(TargetStrafe::class.java) as TargetStrafe?
            val forward = mc.thePlayer.movementInput.moveForward
            val strafe = mc.thePlayer.movementInput.moveStrafe
            val circleStrafe = ts != null && ts.canStrafe() && strafe == 0.0f && forward > 0.0f
            if (circleStrafe) {
                val targetYaw = ts!!.getTargetYaw(mc.thePlayer.rotationYaw, em.y)
                val cap = ts.stepsValue.toFloat()
                var difference = MathHelper.wrapAngleTo180_float(-(currentYaw - targetYaw))
                if (abs(difference) >= cap) {
                    difference = MathHelper.clamp_float(difference, -cap, cap)
                }
                currentYaw = MathHelper.wrapAngleTo180_float(currentYaw + difference)
                val rad = Math.toRadians((currentYaw + 90.0f).toDouble())
                em.x = this.moveSpeed * cos(rad)
                em.z = this.moveSpeed * sin(rad)
            } else {
                currentYaw = mc.thePlayer.rotationYaw
                (mc.thePlayer as IEntityPlayerSP).`oxygen$setMoveSpeed`(em, this.moveSpeed)
            }

            ++this.stage
        }
    }

    fun baseMoveSpeed(): Double {
        var baseSpeed = 0.2872
        if (player != null && mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            val amplifier = mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).amplifier
            baseSpeed *= 1.0 + 0.2 * (amplifier + 1).toDouble()
        }

        return baseSpeed
    }
}
