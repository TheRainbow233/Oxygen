package org.oxygen.module.modules.combat

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.*
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ColorSetting
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.EntityUtils
import org.oxygen.utils.PlayerUtils
import org.oxygen.utils.extensions.getDistanceToEntityBox
import org.oxygen.utils.render.ColorUtils
import org.oxygen.utils.rotation.RotationManager
import org.oxygen.utils.rotation.Rotation
import org.oxygen.utils.rotation.RotationPriority
import org.oxygen.utils.rotation.RotationUtils
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemStack
import net.minecraft.item.ItemSword
import net.minecraft.network.play.client.C02PacketUseEntity
import net.minecraft.network.play.client.C07PacketPlayerDigging
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement
import net.minecraft.util.BlockPos
import net.minecraft.util.EnumFacing
import net.minecraft.util.Vec3
import org.lwjgl.opengl.GL11
import org.oxygen.module.modules.client.Notification
import java.awt.Color
import java.util.*
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.collections.LinkedHashMap
import kotlin.math.cos
import kotlin.math.atan2
import kotlin.math.sqrt
import kotlin.math.sin

@ModuleInfo(name = "KillAura", category = Category.Combat)
class KillAura: Module() {

    private val aps by setting(NumberValue("APS", 10.0, 1.0, 20.0, 1.0))
    private val fov by setting(NumberValue("FOV", 180.0, 10.0, 360.0, 10.0))
    private val range by setting(NumberValue("Range", 3.0, 1.0, 8.0, 0.1))
    private val blockRange by setting(NumberValue("BlockRange", 0.5, 0.0, 4.0, 0.1))
    private val switchDelay by setting(NumberValue("SwitchDelay", 1000.0, 1.0, 2000.0, 100.0))
    private val minTurnSpeed by setting(NumberValue("MinTurnSpeed", 80.0, 1.0, 180.0, 1.0))
    private val maxTurnSpeed by setting(NumberValue("MaxTurnSpeed", 180.0, 1.0, 180.0, 1.0))
    private val hurtTime by setting(NumberValue("HurtTime", 10.0, 0.0, 20.0, 1.0))
    private val postAttack by setting(BooleanValue("PostAttack", false))
    private val raycastCheck by setting(BooleanValue("Raycast", true))
    private val hitThroughBlocks by setting(BooleanValue("HitThroughBlocks", false))
    private val prediction by setting(BooleanValue("Prediction", true))
    private val attackMode by setting(ModeValue("Attack", "Switch", arrayOf("Switch", "Single", "Multi")))
    private val priority by setting(ModeValue("Priority", "Range", arrayOf("Health", "Fov", "Range", "Armor", "Distance")))
    private val blockType by setting(ModeValue("BlockType", "Pre", arrayOf("Pre", "Post")))
    private val autoblock by setting(BooleanValue("AutoBlock", true))
    private val blockOnlyStill by setting(BooleanValue("BlockOnlyStill", false))
    private val scaffoldPass by setting(BooleanValue("ScaffoldPass", false))
    private val esp by setting(BooleanValue("ESP", true))
    private val espColor by setting(
        ModeValue("ESPColor", "White", arrayOf("White", "Blue", "Purple", "Red", "Green", "Custom"))
    )
    private val customEspColor by setting(ColorSetting("CustomESPColor", Color.WHITE.rgb,
        visible = {
            espColor.equals("custom", true)
        },
        onChanged = { value ->
            espColorList["Custom"] = Color(value, true)
        })
    )
    private val autoDisable by setting(BooleanValue("AutoDisable", true))

    companion object {
        @JvmStatic
        var target: EntityLivingBase? = null
        @JvmStatic
        var blocking = false

        private const val BLOCK_REFRESH_MS = 1000.0

        private const val AURA_PERIOD_MS = 1800L
        private const val AURA_RADIUS = 0.6f
        private const val AURA_BAND_HEIGHT = 0.45f
        private const val AURA_RING_STEP_DEG = 15
        private const val AURA_RING_WIDTH = 2.2f
    }

    private var index = 0
    private val switchTimer = DelayTimer()
    private val delayTimer = DelayTimer()
    private val blockRefreshTimer = DelayTimer()
    private val targets = CopyOnWriteArrayList<EntityLivingBase>()

    private var blockSlot = -1
    private var blockItem: ItemStack? = null

    private var rotatedThisTick = false

    override fun onEnable() {
        this.index = 0
        super.onEnable()
    }

    override fun onDisable() {
        this.index = 0
        target = null
        this.targets.clear()
        RotationManager.release()
        if (player != null) {
            unBlock(true)
        }
        super.onDisable()
    }

    @EventTarget
    fun onUpdate(event: MotionEvent) {
        displayName = attackMode
        if (event.motionType == MotionEvent.MotionType.PRE) {
            if (Oxygen.moduleManager.getModule("Scaffold")!!.toggle && scaffoldPass) {
                Notification.info("KillAura", "检测到Scaffold开启，已自动关闭")
                this.toggle = false
                return
            }

            loadTargets()

            if (index >= targets.size) {
                index = 0
            }

            target = if (targets.isEmpty()) {
                null
            } else {
                val t = targets[index]
                if (mc.thePlayer.getDistanceToEntity(t) > range) targets[0] else t
            }

            rotatedThisTick = if (target != null) {
                if (targets.size > 1 && this.switchTimer.hasPassed(switchDelay)) {
                    this.index++
                    this.switchTimer.reset()
                }

                updateRotation(target!!)
            } else {
                targets.clear()
                false
            }

            if (!postAttack) {
                val attacked = rotatedThisTick && target != null && doAttack()
                if (blockType.equals("Pre", ignoreCase = true)) {
                    updateBlock(target != null, attacked)
                }
            } else if (blockType.equals("Pre", ignoreCase = true)) {
                updateBlock(target != null, false)
            }
        }
        if (event.motionType == MotionEvent.MotionType.POST) {
            if (postAttack) {
                val attacked = rotatedThisTick && target != null && doAttack()
                updateBlock(target != null, attacked)
            } else if (blockType.equals("Post", ignoreCase = true)) {
                updateBlock(target != null, false)
            }
        }
    }

    @EventTarget
    fun onWorldChange(event: WorldChangeEvent) {
        if (this.autoDisable) {
            toggle = false
        }
    }

    @EventTarget
    fun onRender3D(event: Render3DEvent) {
        val victim = target ?: return
        if (!esp || victim.isDead || victim.health <= 0f) {
            return
        }
        renderAuraEsp(victim, event.partialTicks)
    }

    private fun renderAuraEsp(victim: EntityLivingBase, partialTicks: Float) {
        val phase = (System.currentTimeMillis() % AURA_PERIOD_MS).toDouble() / AURA_PERIOD_MS
        val rising = phase <= 0.5
        val t = if (rising) phase * 2.0 else 1.0 - phase * 2.0 % 1.0
        val wave = sin(t * Math.PI)
        val bandHeight = (AURA_BAND_HEIGHT * wave).toFloat()
        val lift = ((victim.height + 0.4f) * t).toFloat()

        val rm = mc.renderManager
        val x = victim.lastTickPosX + (victim.posX - victim.lastTickPosX) * partialTicks - rm.viewerPosX
        val y = victim.lastTickPosY + (victim.posY - victim.lastTickPosY) * partialTicks - rm.viewerPosY
        val z = victim.lastTickPosZ + (victim.posZ - victim.lastTickPosZ) * partialTicks - rm.viewerPosZ
        val baseY = y + lift

        val alpha = (0.35 * wave * 250.0).coerceAtMost(1.0).toFloat()
        if (alpha <= 0.001f) {
            return
        }

        val color = espColorValue()
        val cr = color.red / 255f
        val cg = color.green / 255f
        val cb = color.blue / 255f

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS)
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D)
            GL11.glDisable(GL11.GL_LIGHTING)
            GL11.glDisable(GL11.GL_CULL_FACE)
            GL11.glDisable(GL11.GL_DEPTH_TEST)
            GL11.glEnable(GL11.GL_BLEND)
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
            GL11.glEnable(GL11.GL_LINE_SMOOTH)
            GL11.glEnable(GL11.GL_ALPHA_TEST)
            GL11.glAlphaFunc(GL11.GL_GREATER, 0f)
            GL11.glShadeModel(GL11.GL_SMOOTH)

            GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
            var deg = 0
            while (deg <= 360) {
                val angle = Math.toRadians(deg.toDouble())
                val vx = x + sin(angle) * AURA_RADIUS
                val vz = z + cos(angle) * AURA_RADIUS
                GL11.glColor4f(cr, cg, cb, if (rising) 0f else alpha)
                GL11.glVertex3d(vx, baseY, vz)
                GL11.glColor4f(cr, cg, cb, if (rising) alpha else 0f)
                GL11.glVertex3d(vx, baseY + bandHeight, vz)
                deg += AURA_RING_STEP_DEG
            }
            GL11.glEnd()

            val ringY = if (rising) baseY + bandHeight else baseY
            GL11.glLineWidth(AURA_RING_WIDTH)
            GL11.glBegin(GL11.GL_LINE_LOOP)
            var ringDeg = 0
            while (ringDeg < 360) {
                val angle = Math.toRadians(ringDeg.toDouble())
                GL11.glColor4f(cr, cg, cb, 1f)
                GL11.glVertex3d(x + sin(angle) * AURA_RADIUS, ringY, z + cos(angle) * AURA_RADIUS)
                ringDeg += AURA_RING_STEP_DEG
            }
            GL11.glEnd()
        } finally {
            GL11.glPopAttrib()
        }
    }

    private val espColorList = LinkedHashMap(ColorUtils.defaultColors)

    private fun espColorValue(): Color {
        var color = espColorList[espColor]
        if (color == null) {
            color = Color(255, 255, 255)
        }
        return color
    }

    private fun updateBlock(hasTarget: Boolean, attacked: Boolean) {
        val player = mc.thePlayer
        val held = player.heldItem
        val sword = held?.item is ItemSword
        val moving = player.movementInput.moveForward != 0f || player.movementInput.moveStrafe != 0f
                || PlayerUtils.MovementInput()
        val want = hasTarget && autoblock && sword
                && (!blockOnlyStill || !moving)

        if (!want) {
            if (blocking) unBlock(true)
            return
        }

        val lost = !blocking
                || blockSlot != player.inventory.currentItem
                || blockItem !== held
                || blockRefreshTimer.hasPassed(BLOCK_REFRESH_MS)

        if (attacked || lost) {
            doBlock(true)
            blockSlot = player.inventory.currentItem
            blockItem = held
            blockRefreshTimer.reset()
        }
    }

    private fun doBlock(setItemUseInCount: Boolean) {
        if (setItemUseInCount) {
            mc.thePlayer.itemInUseCount = mc.thePlayer.heldItem.maxItemUseDuration
        }
        mc.netHandler.addToSendQueue(C08PacketPlayerBlockPlacement(BlockPos(-1, -1, -1), 255, mc.thePlayer.heldItem, 0f, 0f, 0f))
        blocking = true
    }

    private fun unBlock(setItemUseInCount: Boolean) {
        if (setItemUseInCount) {
            mc.thePlayer.itemInUseCount = 0
        }
        mc.netHandler.addToSendQueue(
            C07PacketPlayerDigging(
                C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                BlockPos.ORIGIN,
                EnumFacing.DOWN
            )
        )
        blocking = false
    }

    private fun hurtTimeOk(entity: EntityLivingBase): Boolean {
        return entity.hurtTime <= hurtTime.toInt()
    }

    private fun doAttack(): Boolean {
        val aps: Int = this.aps.toInt()
        val delayValue = 1000.0F / (aps + getRandomDoubleInRange(-1.0, 1.0))

        if (!this.delayTimer.hasPassed(delayValue) && !(aps == 15 && this.mc.thePlayer.ticksExisted % 3 == 0)) {
            return false
        }

        if (this.attackMode.equals("Multi", true)) {
            val hittable = targets.filter { hurtTimeOk(it) && serverSideCanHit(it) }
            if (hittable.isEmpty()) {
                return false
            }
            unBlockForAttack()
            hittable.forEach { attackEntity(it) }
            delayTimer.reset()
            return true
        }

        val t = target ?: return false
        if (!hurtTimeOk(t) || !serverSideCanHit(t)) {
            return false
        }
        unBlockForAttack()
        attackEntity(t)
        delayTimer.reset()
        return true
    }

    private fun unBlockForAttack() {
        if (blocking) {
            unBlock(true)
        }
    }

    private fun attackRange(): Double = range

    private fun serverSideCanHit(entity: EntityLivingBase): Boolean {
        val dist = attackRange()
        if (mc.thePlayer.getDistanceToEntityBox(entity) > dist) return false
        if (!raycastCheck) return true
        return raycast(RotationManager.getRotation(), dist) === entity
    }

    private fun attackEntity(entity: EntityLivingBase) {
        mc.thePlayer.swingItem()
        AttackEvent(entity).call()
        mc.thePlayer.sendQueue.addToSendQueue(C02PacketUseEntity(entity, C02PacketUseEntity.Action.ATTACK))
        val player = mc.thePlayer
        if (entity is EntityPlayer && player.isSprinting) {
            val keepSprint = KeepSprint.isActive()
            val factor = if (keepSprint) KeepSprint.motionAfterAttack(player.onGround) else 0.6
            player.motionX *= factor
            player.motionZ *= factor
            if (!keepSprint) {
                player.isSprinting = false
            }
        }
    }

    private fun updateRotation(entity: EntityLivingBase): Boolean {
        val dist = attackRange()
        val rotation = adaptiveAim(entity)
        if (raycastCheck && raycast(rotation, dist) !== entity) {
            return false
        }

        val speed = Math.random() * (maxTurnSpeed - minTurnSpeed) + minTurnSpeed
        try {
            if (raycastCheck) {
                RotationManager.setRotations(
                    rotation,
                    speed,
                    { rot -> raycast(rot, dist) === entity },
                    RotationPriority.High,
                    15
                )
            } else {
                RotationManager.setRotations(rotation, speed, RotationPriority.High, 15)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return true
    }

    private fun adaptiveAim(entity: EntityLivingBase): Rotation {
        val dist = attackRange()
        val normal = aimAt(entity)
        if (!raycastCheck || raycast(normal, dist) === entity) return normal

        val box = entity.entityBoundingBox
        val width = box.maxX - box.minX
        val height = box.maxY - box.minY
        val depth = box.maxZ - box.minZ
        val dx = if (prediction) entity.posX - entity.lastTickPosX else 0.0
        val dyOff = if (prediction) entity.posY - entity.lastTickPosY else 0.0
        val dz = if (prediction) entity.posZ - entity.lastTickPosZ else 0.0
        if (dx * dx + dz * dz > 16.0 || Math.abs(dyOff) > 4.0) {
            return normal
        }

        var yPercent = 1.0
        while (yPercent >= 0.0) {
            var xPercent = 1.0
            while (xPercent >= -0.5) {
                var zPercent = 1.0
                while (zPercent >= -0.5) {
                    val point = Vec3(
                        entity.posX + dx + width * xPercent,
                        entity.posY + dyOff + height * yPercent,
                        entity.posZ + dz + depth * zPercent
                    )
                    val candidate = rotationTo(point)
                    if (raycast(candidate, dist) === entity) return candidate
                    zPercent -= 0.5
                }
                xPercent -= 0.5
            }
            yPercent -= 0.25 + Math.random() * 0.1
        }
        return normal
    }

    private fun aimAt(entity: EntityLivingBase): Rotation {
        val box = entity.entityBoundingBox
        val player = mc.thePlayer
        var dx = if (prediction) entity.posX - entity.lastTickPosX else 0.0
        var dyOff = if (prediction) entity.posY - entity.lastTickPosY else 0.0
        var dz = if (prediction) entity.posZ - entity.lastTickPosZ else 0.0
        if (dx * dx + dz * dz > 16.0 || Math.abs(dyOff) > 4.0) {
            dx = 0.0; dyOff = 0.0; dz = 0.0
        }
        val px = entity.posX + dx
        val py = entity.posY + dyOff
        val pz = entity.posZ + dz
        val dy = (player.posY + player.eyeHeight - py)
            .coerceIn(0.0, (box.maxY - box.minY) * 0.9)
        return rotationTo(Vec3(px, py + dy, pz))
    }

    private fun rotationTo(point: Vec3): Rotation {
        val eye = mc.thePlayer.getPositionEyes(1.0f)
        val dx = point.xCoord - eye.xCoord
        val dy = point.yCoord - eye.yCoord
        val dz = point.zCoord - eye.zCoord
        val yaw = Math.toDegrees(atan2(dz, dx)) - 90.0
        val pitch = -Math.toDegrees(atan2(dy, sqrt(dx * dx + dz * dz)))
        return Rotation(yaw.toFloat(), pitch.toFloat())
    }

    private fun raycast(rotation: Rotation, range: Double): Entity? {
        val player = mc.thePlayer
        val world = this.world ?: return null
        val eye = player.getPositionEyes(1.0f)
        val look = RotationUtils.getVectorForRotation(rotation)
        val end = eye.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range)

        val blockHit = if (hitThroughBlocks) null else world.rayTraceBlocks(eye, end, false, true, false)
        var nearest = if (blockHit == null) range else minOf(range, eye.distanceTo(blockHit.hitVec))

        var hit: Entity? = null
        val search = player.entityBoundingBox
            .addCoord(look.xCoord * range, look.yCoord * range, look.zCoord * range)
            .expand(1.0, 1.0, 1.0)
        for (candidate in world.getEntitiesWithinAABBExcludingEntity(player, search)) {
            if (!candidate.canBeCollidedWith()) continue
            val border = candidate.getCollisionBorderSize().toDouble()
            val box = candidate.entityBoundingBox.expand(border, border, border)
            val distance = when {
                box.isVecInside(eye) -> 0.0
                else -> {
                    val intercept = box.calculateIntercept(eye, end) ?: continue
                    eye.distanceTo(intercept.hitVec)
                }
            }
            if (distance <= nearest) {
                nearest = distance
                hit = candidate
            }
        }
        return hit
    }

    private fun loadTargets() {
        val cache = CopyOnWriteArrayList<EntityLivingBase>()
        val size = when(attackMode) {
            "Switch" -> 4
            "Multi" -> Int.MAX_VALUE
            else -> 1
        }
        for (ent in mc.theWorld.loadedEntityList) {
            if (ent !is EntityLivingBase || !EntityUtils.isSelected(ent, true)) {
                continue
            }

            val distance = mc.thePlayer.getDistanceToEntityBox(ent)
            if (distance > (range + this.blockRange)) continue
            if (!hitThroughBlocks && distance > 3.0 && !mc.thePlayer.canEntityBeSeen(ent)) {
                continue
            }
            val entFov = RotationUtils.getRotationDifference(ent)
            val f = fov

            if (f == 180.0 || entFov <= f) {
                cache.add(ent)
                if (cache.size >= size) break
            }
        }
        when (priority) {
            "Health" -> cache.sortBy { it.health }
            "Fov" -> cache.sortBy { RotationUtils.getRotationDifference(it) }
            "Range" -> cache.sortBy { it.getDistanceToEntity(mc.thePlayer) }
            "Armor" -> cache.sortBy { it.totalArmorValue }
            "Distance" -> cache.sortBy { mc.thePlayer.getDistanceToEntityBox(it) }
        }
        this.targets.clear()
        this.targets.addAll(cache)
    }

    private fun getRandomDoubleInRange(minDouble: Double, maxDouble: Double): Double {
        return if (minDouble >= maxDouble) minDouble else Random().nextDouble() * (maxDouble - minDouble) + minDouble
    }
}
