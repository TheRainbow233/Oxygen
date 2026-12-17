package org.oxygen.module.modules.movement

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.MotionEvent
import org.oxygen.event.events.Render3DEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.modules.combat.AntiBot
import org.oxygen.module.modules.combat.KillAura
import org.oxygen.module.modules.player.Teams
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.utils.PlayerUtils
import org.oxygen.utils.other.MathUtils
import org.oxygen.utils.rotation.RotationUtils
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.block.BlockAir
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.BlockPos
import net.minecraft.util.MathHelper
import net.minecraft.util.Vec3
import org.lwjgl.opengl.GL11
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@ModuleInfo(name = "TargetStrafe", category = Category.Movement)
class TargetStrafe : Module() {

    private val Radius = setting(NumberValue("Radius", 2.0, 0.1, 5.0, 0.1))
    private val ESP = setting(BooleanValue("ESP", true))

    private val targetMode = setting(ModeValue("TargetMode", "Nearby", arrayOf("Nearby", "Priority", "Aura Only")))
    private val range = setting(NumberValue("Range", 5.0, 1.0, 10.0, 0.1))
    private val teams = setting(BooleanValue("Teams", false))

    private val pathMode = setting(ModeValue("PathMode", "Normal", arrayOf("Normal", "Adaptive")))
    private val behind = setting(BooleanValue("Behind", false))
    private val offset = setting(
        NumberValue("Offset", 0.0, -180.0, 180.0, 5.0, visible = Setting.Visibility { behind.value })
    )
    private val steps = setting(NumberValue("Steps", 60.0, 15.0, 180.0, 1.0))
    private val jitterDist = setting(NumberValue("JitterDist", 0.0, 0.0, 2.0, 0.1))
    private val jitterFreq = setting(NumberValue("JitterFreq", 0.5, 0.0, 2.0, 0.1))

    private val antiStuck = setting(BooleanValue("AntiStuck", true))
    private val antiVoid = setting(
        BooleanValue("AntiVoid", false, visible = Setting.Visibility { antiStuck.value })
    )

    @JvmField
    var target: EntityLivingBase? = null

    private var reverse = false
    private val flipTimer = DelayTimer()

    val stepsValue: Double get() = steps.value

    fun isSmart(): Boolean = pathMode.value == "Adaptive"

    override fun onEnable() {
        reverse = false
        target = null
        flipTimer.reset()
        super.onEnable()
    }

    override fun onDisable() {
        target = null
        super.onDisable()
    }

    @EventTarget
    private fun onMotion(em: MotionEvent) {
        if (em.motionType != MotionEvent.MotionType.PRE) return
        displayName = pathMode.value
        updateTarget()
        if (antiStuck.value && flipTimer.hasPassed(450.0)) {
            val inVoid = antiVoid.value && PlayerUtils.isMoving() && isVoidBelow()
            if (mc.thePlayer.isCollidedHorizontally || inVoid) {
                reverse = !reverse
                flipTimer.reset()
            }
        }
    }

    @EventTarget
    private fun onRender(event: Render3DEvent) {
        if (!ESP.value || !inGame) return
        val t = target ?: return
        if (!t.isEntityAlive || t.worldObj !== mc.theWorld) return
        drawCircle(t, event.partialTicks, Radius.value)
    }

    fun canStrafe(): Boolean = toggle && target != null

    private fun updateTarget() {
        val player = this.player ?: run { target = null; return }
        val world = this.world ?: run { target = null; return }
        val mode = targetMode.value
        if (mode.equals("Aura Only", ignoreCase = true)) {
            val aura = Oxygen.moduleManager.getModule(KillAura::class.java) as? KillAura
            target = if (aura != null && aura.toggle) KillAura.target else null
            return
        }

        val antiBot = Oxygen.moduleManager.getModule(AntiBot::class.java) as? AntiBot
        val teamsMod = Oxygen.moduleManager.getModule(Teams::class.java) as? Teams
        val auraTarget = if ((Oxygen.moduleManager.getModule(KillAura::class.java) as? KillAura)?.toggle == true)
            KillAura.target else null
        val priority = mode.equals("Priority", ignoreCase = true)
        val maxRange = range.value.toFloat()

        var best: EntityLivingBase? = null
        var bestScore = Double.MAX_VALUE
        for (ent in world.playerEntities) {
            if (ent === player || !ent.isEntityAlive) continue
            if (antiBot != null && antiBot.isBot(ent)) continue
            if (teams.value && teamsMod != null && teamsMod.isOnSameTeam(ent)) continue
            val dist = player.getDistanceToEntity(ent)
            if (dist > maxRange) continue
            val score = if (priority && ent === auraTarget) -1.0 else dist.toDouble()
            if (score < bestScore) {
                bestScore = score
                best = ent
            }
        }
        target = best
    }

    fun getTargetYaw(speedYaw: Float, motionY: Double): Float {
        val t = target ?: return speedYaw
        val player = this.player ?: return speedYaw
        val world = this.world ?: return speedYaw
        if (!toggle || !t.isEntityAlive || t.worldObj !== world) return speedYaw
        if (isModuleOn("Scaffold")) return speedYaw

        var rad = Radius.value
        if (jitterDist.value > 0.0) {
            val add = jitterDist.value
            val freq = jitterFreq.value
            val percent = (1.0 + freq) * player.ticksExisted / 5.0
            rad += sin(percent) * add
        }

        val x = t.posX
        val y = t.posY
        val z = t.posZ
        val factor = 10
        var closest = -1
        var lowestDist = Double.MAX_VALUE
        val posList = ArrayList<Vec3>()
        val diff = MathUtils.getIncremental(
            MathHelper.wrapAngleTo180_float(RotationUtils.getRotations(t).yaw - 90F).toDouble(), 10.0
        )
        val smart = isSmart()
        val checkVoid = !isModuleOn("Fly") && !isModuleOn("LongJump")

        for (i in 0 until 36) {
            val i1 = i * if (reverse) -1 else 1
            if (i > if (behind.value) 10 else 2) break

            val angle = (i1 * factor + diff) * (Math.PI * 2.0 / 360.0)
            val cosA = cos(angle)
            val sinA = sin(angle)
            var rotX = rad * cosA
            var rotZ = rad * sinA

            if (smart) {
                val validPoints = ArrayList<Vec3>()
                for (bruh in 1 until 30) {
                    val posRad = rad + 0.1 * bruh
                    val px = posRad * cosA
                    val pz = posRad * sinA
                    if (isCandidateFine(t, px, pz, motionY, checkVoid)) validPoints.add(Vec3(px, 0.0, pz))
                }
                val lowest = (rad / 0.1).toInt()
                for (bruh in 1 until max(1, lowest)) {
                    val posRad = rad - 0.1 * bruh
                    val px = posRad * cosA
                    val pz = posRad * sinA
                    if (isCandidateFine(t, px, pz, motionY, checkVoid)) validPoints.add(Vec3(px, 0.0, pz))
                }
                if (validPoints.isNotEmpty()) {
                    var bestPoint: Vec3? = null
                    var bestRadDiff = Double.MAX_VALUE
                    for (vp in validPoints) {
                        val r = Math.sqrt(vp.xCoord * vp.xCoord + vp.zCoord * vp.zCoord)
                        val radDiff = abs(r - rad)
                        if (radDiff < bestRadDiff) {
                            bestRadDiff = radDiff
                            bestPoint = vp
                        }
                    }
                    if (bestPoint != null) {
                        rotX = bestPoint.xCoord
                        rotZ = bestPoint.zCoord
                    }
                }
            }

            posList.add(Vec3(rotX, 0.0, rotZ))
            val distance = player.getDistance(x + rotX, player.posY, z + rotZ) +
                    t.getDistance(x + rotX, t.posY, z + rotZ)
            if (distance < lowestDist) {
                lowestDist = distance
                closest = i
            }
        }
        if (posList.isEmpty()) return speedYaw

        if (behind.value) {
            var bestPos: Vec3? = null
            for (vec in posList) {
                val currentYaw = getEntityYawToPos(t, vec.xCoord, vec.zCoord)
                val bestYaw = if (bestPos == null) 0F else getEntityYawToPos(t, bestPos.xCoord, bestPos.zCoord)
                val bestDistance = abs(MathHelper.wrapAngleTo180_float(bestYaw)).toDouble()
                val currentDistance = abs(MathHelper.wrapAngleTo180_float(currentYaw)).toDouble()
                if (currentDistance >= bestDistance && currentDistance > 150.0) {
                    bestPos = vec
                }
            }
            if (bestPos != null) {
                return speedYaw + getYawChangeGiven(x + bestPos.xCoord, z + bestPos.zCoord, speedYaw)
            }
        }

        val next = (max(closest, 0) + 1) % posList.size
        val vestPos = posList[next]
        return speedYaw + getYawChangeGiven(x + vestPos.xCoord, z + vestPos.zCoord, speedYaw)
    }

    private fun isCandidateFine(t: EntityLivingBase, rotX: Double, rotZ: Double, motionY: Double, checkVoid: Boolean): Boolean {
        val player = this.player ?: return false
        val world = this.world ?: return false
        val diffX = t.posX + rotX - player.posX
        val diffZ = t.posZ + rotZ - player.posZ

        var correctedY = motionY
        val pb = player.entityBoundingBox
        val tempBox = AxisAlignedBB(pb.minX, pb.minY, pb.minZ, pb.maxX, pb.maxY, pb.maxZ).offset(diffX, 0.0, diffZ)
        val colliding = world.getCollidingBoundingBoxes(player, tempBox.addCoord(0.0, correctedY, 0.0))
        for (box in colliding) {
            correctedY = box.calculateYOffset(tempBox, correctedY)
        }
        if (correctedY != motionY) correctedY += 0.1

        val free = world.getCollidingBoundingBoxes(
            player, player.entityBoundingBox.offset(diffX, correctedY, diffZ).expand(0.4, 0.0, 0.4)
        ).isEmpty()
        if (!free) return false

        if (checkVoid) {
            var yy = t.posY.toInt()
            while (yy >= 0) {
                if (world.getBlockState(BlockPos(t.posX + rotX, yy.toDouble(), t.posZ + rotZ)).block !is BlockAir) {
                    return true
                }
                yy--
            }
            return false
        }
        return true
    }

    private fun isVoidBelow(): Boolean {
        val player = this.player ?: return false
        val world = this.world ?: return false
        val offsets = arrayOf(
            doubleArrayOf(0.4, 0.4), doubleArrayOf(-0.4, 0.4),
            doubleArrayOf(0.4, -0.4), doubleArrayOf(-0.4, -0.4)
        )
        for (o in offsets) {
            val px = player.posX + o[0]
            val pz = player.posZ + o[1]
            var y = player.posY.toInt()
            while (y >= 0) {
                if (world.getBlockState(BlockPos(px, y.toDouble(), pz)).block !is BlockAir) return false
                y--
            }
        }
        return true
    }

    private fun getEntityYawToPos(entity: EntityLivingBase, posX: Double, posZ: Double): Float {
        val yawToEntity: Double = if (posZ < 0.0 && posX < 0.0) {
            90.0 + Math.toDegrees(Math.atan(posZ / posX))
        } else if (posZ < 0.0 && posX > 0.0) {
            -90.0 + Math.toDegrees(Math.atan(posZ / posX))
        } else {
            Math.toDegrees(-Math.atan(posX / posZ))
        }
        val lastDelta = MathHelper.clamp_float((entity.rotationYaw - entity.prevRotationYaw) * 6F, -90F, 90F)
        return MathHelper.wrapAngleTo180_float(
            -((entity.rotationYaw + lastDelta + offset.value.toFloat()) - yawToEntity.toFloat())
        )
    }

    private fun getYawChangeGiven(posX: Double, posZ: Double, yaw: Float): Float {
        val player = this.player ?: return 0F
        val deltaX = posX - player.posX
        val deltaZ = posZ - player.posZ
        val yawToEntity: Double = if (deltaZ < 0.0 && deltaX < 0.0) {
            90.0 + Math.toDegrees(Math.atan(deltaZ / deltaX))
        } else if (deltaZ < 0.0 && deltaX > 0.0) {
            -90.0 + Math.toDegrees(Math.atan(deltaZ / deltaX))
        } else {
            Math.toDegrees(-Math.atan(deltaX / deltaZ))
        }
        return MathHelper.wrapAngleTo180_float(-(yaw - yawToEntity.toFloat()))
    }

    private fun isModuleOn(name: String): Boolean = Oxygen.moduleManager.getModule(name)?.toggle == true

    private fun drawCircle(entity: Entity, partialTicks: Float, rad: Double) {
        if (rad <= 0.02) return
        val rm = mc.renderManager
        val pt = partialTicks.toDouble()
        val cx = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * pt - rm.viewerPosX
        val cy = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * pt - rm.viewerPosY + 0.015
        val cz = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * pt - rm.viewerPosZ

        val glowHalf = min(0.12, max(0.04, rad * 0.5))
        val segs = 96
        val bands = 12
        val breathe = 0.86f + 0.14f * sin((System.nanoTime() / 1.0e9) * 2.2).toFloat()

        val cosT = FloatArray(segs + 1)
        val sinT = FloatArray(segs + 1)
        for (i in 0..segs) {
            val a = i.toDouble() * Math.PI * 2.0 / segs
            cosT[i] = cos(a).toFloat()
            sinT[i] = sin(a).toFloat()
        }

        val offs = FloatArray(bands + 1)
        val alphas = FloatArray(bands + 1)
        for (j in 0..bands) {
            val s = -1f + 2f * j / bands
            offs[j] = s * glowHalf.toFloat()
            val uc = s / 0.14f
            val uh = s / 0.5f
            val core = exp(-(uc * uc))
            val halo = exp(-(uh * uh)) * (1f - s * s)
            alphas[j] = (core * 0.92f + halo * 0.34f).coerceIn(0f, 1f) * breathe
        }

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS)
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D)
            GL11.glDisable(GL11.GL_LIGHTING)
            GL11.glDisable(GL11.GL_CULL_FACE)
            GL11.glDisable(GL11.GL_ALPHA_TEST)
            GL11.glDisable(GL11.GL_DEPTH_TEST)
            GL11.glDepthMask(false)
            GL11.glEnable(GL11.GL_BLEND)
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE)
            GL11.glShadeModel(GL11.GL_SMOOTH)

            GL11.glBegin(GL11.GL_QUADS)
            for (j in 0 until bands) {
                val r0 = (rad + offs[j]).toFloat().coerceAtLeast(0f)
                val r1 = (rad + offs[j + 1]).toFloat().coerceAtLeast(0f)
                val a0 = alphas[j]
                val a1 = alphas[j + 1]
                for (i in 0 until segs) {
                    GL11.glColor4f(1f, 1f, 1f, a0)
                    GL11.glVertex3d(cx + r0 * cosT[i], cy, cz + r0 * sinT[i])
                    GL11.glVertex3d(cx + r0 * cosT[i + 1], cy, cz + r0 * sinT[i + 1])
                    GL11.glColor4f(1f, 1f, 1f, a1)
                    GL11.glVertex3d(cx + r1 * cosT[i + 1], cy, cz + r1 * sinT[i + 1])
                    GL11.glVertex3d(cx + r1 * cosT[i], cy, cz + r1 * sinT[i])
                }
            }
            GL11.glEnd()
        } finally {
            GL11.glPopAttrib()
        }
    }
}
