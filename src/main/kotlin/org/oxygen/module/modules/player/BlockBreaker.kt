package org.oxygen.module.modules.player

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.MotionEvent
import org.oxygen.event.events.Render3DEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.modules.combat.KillAura
import org.oxygen.module.modules.world.Scaffold
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ItemSetting
import org.oxygen.module.setting.ItemType
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.utils.render.RenderUtil
import org.oxygen.utils.rotation.Rotation
import org.oxygen.utils.rotation.RotationManager
import org.oxygen.utils.rotation.RotationPriority
import org.oxygen.utils.rotation.RotationUtils
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.block.Block
import net.minecraft.block.BlockBed
import net.minecraft.block.BlockChest
import net.minecraft.block.BlockDoor
import net.minecraft.block.BlockFence
import net.minecraft.block.BlockFenceGate
import net.minecraft.block.BlockLiquid
import net.minecraft.block.BlockStairs
import net.minecraft.block.BlockTrapDoor
import net.minecraft.block.BlockWall
import net.minecraft.block.material.Material
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.init.Blocks
import net.minecraft.item.ItemStack
import net.minecraft.network.play.client.C07PacketPlayerDigging
import net.minecraft.network.play.client.C09PacketHeldItemChange
import net.minecraft.potion.Potion
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.BlockPos
import net.minecraft.util.EnumFacing
import net.minecraft.util.MathHelper
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3
import org.lwjgl.opengl.GL11
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sqrt

@ModuleInfo(name = "BlockBreaker", category = Category.Player)
class BlockBreaker : Module() {

    private val mode by setting(ModeValue("Mode", "Legit", arrayOf("Legit", "Instant", "Aggressive")))
    private val blocksSetting = setting(
        ItemSetting(
            "Blocks", ItemType.BLOCK,
            listOfNotNull(ItemSetting.stackForBlock(Blocks.bed))
        )
    )
    private val range by setting(NumberValue("Range", 4.5, 1.0, 20.0, 0.1))
    private val fov by setting(NumberValue("FOV", 360.0, 10.0, 360.0, 10.0))
    private val delay by setting(
        NumberValue("Delay", 50.0, 0.0, 1000.0, 10.0, Setting.Visibility { !mode.equals("Legit", true) })
    )
    private val breakNearBlock by setting(BooleanValue("BreakNearBlock", true))
    private val throughWalls by setting(BooleanValue("ThroughWalls", false))
    private val rotate by setting(BooleanValue("Rotate", true))
    private val rotationSpeed by setting(
        NumberValue("RotationSpeed", 180.0, 10.0, 180.0, 10.0, Setting.Visibility { rotate })
    )
    private val swing by setting(BooleanValue("Swing", true))
    private val esp by setting(BooleanValue("ESP", true))

    private data class BreakTarget(
        val pos: BlockPos,
        val face: EnumFacing,
        val aimPoint: Vec3,
        val isTarget: Boolean,
        val distanceSq: Double
    )

    private var target: BreakTarget? = null
    private var startedLegit = false
    private var swingCounter = 0
    private val breakDelay = DelayTimer()
    private val scanDelay = DelayTimer()
    private var lastAggressivePos: BlockPos? = null
    private var lastAggressiveFace: EnumFacing? = null
    private var instantPos: BlockPos? = null
    private var instantFace: EnumFacing? = null
    private var instantTicksLeft = 0
    private var instantOriginalSlot = -1

    override fun onEnable() {
        clearState(true)
        breakDelay.reset(1000L)
        scanDelay.reset()
    }

    override fun onDisable() {
        clearState(true)
    }

    @EventTarget
    fun onMotion(event: MotionEvent) {
        displayName = mode
        if (event.motionType == MotionEvent.MotionType.PRE) {
            val player = mc.thePlayer
            val world = mc.theWorld
            if (player == null || world == null || mc.currentScreen != null || !player.isEntityAlive) {
                clearState(true)
                return
            }
            if (shouldYield()) {
                clearState(true)
                return
            }
            val eyes = player.getPositionEyes(1f)
            val current = target
            if (current != null && !isTargetValid(current, eyes)) {
                clearState(false)
            }
            if (target == null && scanDelay.hasPassed(50.0)) {
                scanDelay.reset()
                target = scanTarget(eyes)
            }
            target?.let { t ->
                if (rotate) requestRotation(t)
            }
        } else {
            if (!inGame || mc.currentScreen != null) {
                clearState(true)
                return
            }
            if (shouldYield()) {
                clearState(true)
                return
            }
            val t = target ?: return
            when {
                mode.equals("Legit", true) -> handleLegit(t)
                mode.equals("Instant", true) -> handleInstant(t)
                else -> handleAggressive(t)
            }
        }
    }

    @EventTarget
    fun onRender3D(event: Render3DEvent?) {
        if (!esp) return
        val t = target ?: return
        val rm = mc.renderManager
        val world = mc.theWorld
        val h = if (world != null && world.getBlockState(t.pos).block is BlockBed) 0.5625 else 1.0
        val box = AxisAlignedBB(
            t.pos.x - rm.viewerPosX, t.pos.y - rm.viewerPosY, t.pos.z - rm.viewerPosZ,
            t.pos.x + 1.0 - rm.viewerPosX, t.pos.y + h - rm.viewerPosY, t.pos.z + 1.0 - rm.viewerPosZ
        )
        GL11.glPushMatrix()
        GL11.glEnable(3042)
        GL11.glBlendFunc(770, 771)
        GL11.glDisable(3553)
        GL11.glEnable(2848)
        GL11.glDisable(2929)
        GL11.glDepthMask(false)

        GL11.glColor4f(1f, 0.15f, 0.15f, 0.15f)
        RenderUtil.drawBoundingBox(box)
        GL11.glColor4f(1f, 0.15f, 0.15f, 0.9f)
        GL11.glLineWidth(1.0f)
        RenderUtil.drawOutlinedBoundingBox(box)

        GL11.glDisable(2848)
        GL11.glEnable(3553)
        GL11.glEnable(2929)
        GL11.glDepthMask(true)
        GL11.glDisable(3042)
        GL11.glPopMatrix()
        GL11.glColor4f(1f, 1f, 1f, 1f)
    }

    private fun handleLegit(t: BreakTarget) {
        val controller = mc.playerController ?: return
        if (!startedLegit) {
            if (rotate && !isAimedAt(t)) return
            controller.clickBlock(t.pos, t.face)
            startedLegit = true
            swingCounter = 0
            if (swing) mc.thePlayer.swingItem()
            return
        }
        controller.onPlayerDamageBlock(t.pos, t.face)
        if (swing && ++swingCounter % 4 == 0) {
            mc.thePlayer.swingItem()
        }
    }

    private fun handleInstant(t: BreakTarget) {
        val pendingPos = instantPos
        if (pendingPos != null) {
            if (pendingPos != t.pos) {
                abortInstant()
                return
            }
            instantTicksLeft--
            if (instantTicksLeft <= 0) {
                sendDig(t.pos, t.face, C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK)
                if (swing) mc.thePlayer.swingItem()
                restoreInstantSlot()
                instantPos = null
                instantFace = null
                instantTicksLeft = 0
                breakDelay.reset()
            } else if (swing) {
                mc.thePlayer.swingItem()
            }
            return
        }

        if (!breakDelay.hasPassed(delay)) return
        if (!isAimedAt(t)) return
        val world = this.world ?: return
        val block = world.getBlockState(t.pos).block
        val hardness = try {
            block.getBlockHardness(world, t.pos)
        } catch (_: Throwable) {
            -1f
        }
        if (hardness < 0f) return

        val player = mc.thePlayer
        val originalSlot = player.inventory.currentItem
        val held = player.inventory.getCurrentItem()
        val bestSlot = findBestInstantToolSlot(block, held)
        val stack = if (bestSlot != -1) {
            sendHeldSlot(bestSlot)
            instantOriginalSlot = originalSlot
            player.inventory.getStackInSlot(bestSlot)
        } else {
            instantOriginalSlot = -1
            held
        }
        val ticks = instantBreakTicks(t.pos, block, stack)
        sendDig(t.pos, t.face, C07PacketPlayerDigging.Action.START_DESTROY_BLOCK)
        if (swing) mc.thePlayer.swingItem()
        instantPos = t.pos
        instantFace = t.face
        instantTicksLeft = ticks
    }

    private fun abortInstant() {
        val pos = instantPos ?: return
        val world = mc.theWorld
        if (world != null && !world.getBlockState(pos).block.isAir(world, pos)) {
            sendDig(pos, instantFace ?: EnumFacing.UP, C07PacketPlayerDigging.Action.ABORT_DESTROY_BLOCK)
        }
        restoreInstantSlot()
        instantPos = null
        instantFace = null
        instantTicksLeft = 0
    }

    private fun restoreInstantSlot() {
        if (instantOriginalSlot >= 0) {
            sendHeldSlot(instantOriginalSlot)
            instantOriginalSlot = -1
        }
    }

    private fun sendHeldSlot(slot: Int) {
        mc.netHandler.addToSendQueue(C09PacketHeldItemChange(slot))
    }

    private fun findBestInstantToolSlot(block: Block, held: ItemStack?): Int {
        var bestSlot = -1
        var bestSpeed = toolSpeed(held, block)
        if (bestSpeed < 1.0f) bestSpeed = 1.0f
        val inventory = mc.thePlayer.inventory
        for (slot in 0..8) {
            val stack = inventory.getStackInSlot(slot) ?: continue
            if (stack === held) continue
            val speed = toolSpeed(stack, block)
            if (speed > bestSpeed + 1.0e-3f) {
                bestSpeed = speed
                bestSlot = slot
            }
        }
        return bestSlot
    }

    private fun toolSpeed(stack: ItemStack?, block: Block): Float {
        if (stack == null) return 1.0f
        var speed = stack.getStrVsBlock(block)
        if (speed > 1.0f) {
            val efficiency = EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack)
            if (efficiency > 0) speed += (efficiency * efficiency + 1).toFloat()
        }
        return speed
    }

    private fun instantBreakTicks(pos: BlockPos, block: Block, stack: ItemStack?): Int {
        val world = this.world ?: return 2
        val player = this.player ?: return 2
        val hardness = try {
            block.getBlockHardness(world, pos)
        } catch (_: Throwable) {
            -1f
        }
        if (hardness <= 0f) return 2
        var speed = toolSpeed(stack, block)
        if (player.isPotionActive(Potion.digSpeed)) {
            speed *= 1.0f + (player.getActivePotionEffect(Potion.digSpeed).amplifier + 1) * 0.2f
        }
        if (player.isPotionActive(Potion.digSlowdown)) {
            val amplifier = player.getActivePotionEffect(Potion.digSlowdown).amplifier
            speed *= when (amplifier) {
                0 -> 0.3f
                1 -> 0.09f
                2 -> 0.0027f
                else -> 8.1e-4f
            }
        }
        if (player.isInsideOfMaterial(Material.water) && !EnchantmentHelper.getAquaAffinityModifier(player)) {
            speed /= 5.0f
        }
        if (!player.onGround) speed /= 5.0f
        val canHarvest = block.getMaterial().isToolNotRequired() || stack != null && stack.canHarvestBlock(block)
        val progressPerTick = speed / hardness / (if (canHarvest) 30.0f else 100.0f)
        if (progressPerTick <= 0.0f) return 2
        return (ceil(1.0 / progressPerTick).toInt() + 1).coerceIn(2, 60)
    }

    private fun handleAggressive(t: BreakTarget) {
        if (!breakDelay.hasPassed(delay)) return
        val oldPos = lastAggressivePos
        if (oldPos != null && oldPos != t.pos) {
            val oldFace = lastAggressiveFace ?: EnumFacing.DOWN
            val oldState = mc.theWorld.getBlockState(oldPos)
            if (!oldState.block.isAir(mc.theWorld, oldPos)) {
                sendDig(oldPos, oldFace, C07PacketPlayerDigging.Action.ABORT_DESTROY_BLOCK)
            }
        }
        sendDig(t.pos, t.face, C07PacketPlayerDigging.Action.START_DESTROY_BLOCK)
        sendDig(t.pos, t.face, C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK)
        if (swing) mc.thePlayer.swingItem()
        lastAggressivePos = t.pos
        lastAggressiveFace = t.face
        breakDelay.reset()
    }

    private fun sendDig(pos: BlockPos, face: EnumFacing, action: C07PacketPlayerDigging.Action) {
        mc.netHandler.addToSendQueue(C07PacketPlayerDigging(action, pos, face))
    }

    private fun clearState(sendAbort: Boolean) {
        abortInstant()
        if (startedLegit) {
            startedLegit = false
            try {
                mc.playerController?.resetBlockRemoving()
            } catch (_: Throwable) {
            }
        }
        if (sendAbort) {
            val pos = lastAggressivePos
            val world = mc.theWorld
            if (pos != null && world != null && !world.getBlockState(pos).block.isAir(world, pos)) {
                sendDig(pos, lastAggressiveFace ?: EnumFacing.DOWN, C07PacketPlayerDigging.Action.ABORT_DESTROY_BLOCK)
            }
        }
        lastAggressivePos = null
        lastAggressiveFace = null
        target = null
        swingCounter = 0
    }

    private fun isWatched(block: Block): Boolean =
        blocksSetting.containsBlock(block)

    private fun scanTarget(eyes: Vec3): BreakTarget? {
        if (blocksSetting.value.isEmpty()) return null
        val player = this.player ?: return null
        val world = this.world ?: return null
        val baseX = MathHelper.floor_double(player.posX)
        val baseY = MathHelper.floor_double(player.posY)
        val baseZ = MathHelper.floor_double(player.posZ)
        val r = ceil(range).toInt() + 1
        val rangeSq = (range + 0.5) * (range + 0.5)
        val scanRangeSq = (range + 2.0) * (range + 2.0)
        val seenBeds = HashSet<BlockPos>()
        val scanPos = BlockPos.MutableBlockPos()
        var best: BreakTarget? = null

        for (dx in -r..r) {
            for (dy in -r..r) {
                for (dz in -r..r) {
                    val cx = baseX + dx + 0.5 - eyes.xCoord
                    val cy = baseY + dy + 0.5 - eyes.yCoord
                    val cz = baseZ + dz + 0.5 - eyes.zCoord
                    if (cx * cx + cy * cy + cz * cz > scanRangeSq) continue
                    scanPos.set(baseX + dx, baseY + dy, baseZ + dz)
                    val state = world.getBlockState(scanPos)
                    val block = state.block
                    if (!isWatched(block)) continue
                    val pos = BlockPos(baseX + dx, baseY + dy, baseZ + dz)

                    val candidate: BreakTarget?
                    if (block is BlockBed) {
                        val facing = state.getValue(BlockBed.FACING)
                        val part = state.getValue(BlockBed.PART)
                        val footPos = if (part == BlockBed.EnumPartType.FOOT) pos else pos.offset(facing.opposite)
                        if (!seenBeds.add(footPos)) continue
                        val headPos = footPos.offset(facing)

                        val footDist = eyes.squareDistanceTo(Vec3(footPos.x + 0.5, footPos.y + 0.5, footPos.z + 0.5))
                        val headDist = eyes.squareDistanceTo(Vec3(headPos.x + 0.5, headPos.y + 0.5, headPos.z + 0.5))
                        if (footDist > rangeSq && headDist > rangeSq) continue

                        if (fov < 359.5) {
                            val rotFoot = rotationTo(Vec3(footPos.x + 0.5, footPos.y + 0.5, footPos.z + 0.5))
                            if (angleDifference(rotFoot) > fov) continue
                        }
                        candidate = findBedTarget(footPos, headPos, eyes, rangeSq)
                    } else {
                        val center = Vec3(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)
                        val dist = eyes.squareDistanceTo(center)
                        if (dist > rangeSq) continue
                        if (fov < 359.5) {
                            val rot = rotationTo(center)
                            if (angleDifference(rot) > fov) continue
                        }
                        candidate = findBlockTarget(pos, eyes, rangeSq)
                    }
                    if (candidate == null) continue

                    val cur = best
                    if (cur == null) {
                        best = candidate
                    } else if (candidate.isTarget && !cur.isTarget) {
                        best = candidate
                    } else if (candidate.isTarget == cur.isTarget && candidate.distanceSq < cur.distanceSq) {
                        best = candidate
                    }
                }
            }
        }
        return best
    }

    private fun findBedTarget(footPos: BlockPos, headPos: BlockPos, eyes: Vec3, rangeSq: Double): BreakTarget? {
        val world = this.world ?: return null
        val halves = arrayOf(footPos, headPos)

        var direct: BreakTarget? = null
        for (half in halves) {
            for (face in EnumFacing.values()) {
                if (face == EnumFacing.DOWN) continue
                if (!throughWalls && !isOpenBlock(half.offset(face))) continue
                val aim = bedAimPoint(half, face)
                val dist = eyes.squareDistanceTo(aim)
                if (dist > rangeSq) continue
                if (!throughWalls && !isVisible(half, aim)) continue
                if (direct == null || dist < direct.distanceSq) {
                    direct = BreakTarget(half, face, aim, true, dist)
                }
            }
        }
        if (direct != null) return direct

        if (!breakNearBlock) return null
        var blocker: BreakTarget? = null
        var blockerHardness = Float.MAX_VALUE
        for (half in halves) {
            for (face in EnumFacing.values()) {
                val adj = half.offset(face)
                val state = world.getBlockState(adj)
                val block = state.block
                if (isWatched(block) || !isObstructive(adj, block)) continue
                val hardness = try {
                    block.getBlockHardness(world, adj)
                } catch (_: Throwable) {
                    -1f
                }
                if (hardness < 0f) continue
                val aim = closestFaceAimPoint(adj, eyes)
                val dist = eyes.squareDistanceTo(aim)
                if (dist > rangeSq) continue
                if (!throughWalls && !isVisible(adj, aim)) continue
                if (blocker == null || hardness < blockerHardness || (hardness == blockerHardness && dist < blocker.distanceSq)) {
                    blocker = BreakTarget(adj, closestFace(adj, eyes), aim, false, dist)
                    blockerHardness = hardness
                }
            }
        }

        val rayPoints = ArrayList<Vec3>(4)
        for (half in halves) {
            rayPoints.add(Vec3(half.x + 0.5, half.y + 0.5, half.z + 0.5))
            rayPoints.add(Vec3(half.x + 0.5, half.y + 0.5625, half.z + 0.5))
        }
        val visibleBlocker = findVisibleBlocker(rayPoints, eyes, rangeSq)
        if (visibleBlocker != null) {
            val candidate = visibleBlocker.first
            val hardness = visibleBlocker.second
            if (blocker == null || hardness < blockerHardness || (hardness == blockerHardness && candidate.distanceSq < blocker.distanceSq)) {
                blocker = candidate
            }
        }
        return blocker
    }

    private fun findBlockTarget(pos: BlockPos, eyes: Vec3, rangeSq: Double): BreakTarget? {
        val world = this.world ?: return null
        var direct: BreakTarget? = null
        for (face in EnumFacing.values()) {
            if (face == EnumFacing.DOWN) continue
            if (!throughWalls && !isOpenBlock(pos.offset(face))) continue
            val aim = faceAimPoint(pos, face)
            val dist = eyes.squareDistanceTo(aim)
            if (dist > rangeSq) continue
            if (!throughWalls && !isVisible(pos, aim)) continue
            if (direct == null || dist < direct.distanceSq) {
                direct = BreakTarget(pos, face, aim, true, dist)
            }
        }
        if (direct != null) return direct

        if (!breakNearBlock) return null
        var blocker: BreakTarget? = null
        var blockerHardness = Float.MAX_VALUE
        for (face in EnumFacing.values()) {
            val adj = pos.offset(face)
            val state = world.getBlockState(adj)
            val block = state.block
            if (isWatched(block) || !isObstructive(adj, block)) continue
            val hardness = try {
                block.getBlockHardness(world, adj)
            } catch (_: Throwable) {
                -1f
            }
            if (hardness < 0f) continue
            val aim = closestFaceAimPoint(adj, eyes)
            val dist = eyes.squareDistanceTo(aim)
            if (dist > rangeSq) continue
            if (!throughWalls && !isVisible(adj, aim)) continue
            if (blocker == null || hardness < blockerHardness || (hardness == blockerHardness && dist < blocker.distanceSq)) {
                blocker = BreakTarget(adj, closestFace(adj, eyes), aim, false, dist)
                blockerHardness = hardness
            }
        }

        val rayPoints = ArrayList<Vec3>(7)
        rayPoints.add(Vec3(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5))
        for (face in EnumFacing.values()) rayPoints.add(faceAimPoint(pos, face))
        val visibleBlocker = findVisibleBlocker(rayPoints, eyes, rangeSq)
        if (visibleBlocker != null) {
            val candidate = visibleBlocker.first
            val hardness = visibleBlocker.second
            if (blocker == null || hardness < blockerHardness || (hardness == blockerHardness && candidate.distanceSq < blocker.distanceSq)) {
                blocker = candidate
            }
        }
        return blocker
    }

    private fun findVisibleBlocker(points: List<Vec3>, eyes: Vec3, rangeSq: Double): Pair<BreakTarget, Float>? {
        val world = this.world ?: return null
        var best: BreakTarget? = null
        var bestHardness = Float.MAX_VALUE
        for (point in points) {
            val hit = raycastTo(point, range + 2.0) ?: continue
            if (hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) continue
            val pos = hit.blockPos ?: continue
            val hitVec = hit.hitVec ?: continue
            val state = world.getBlockState(pos)
            val block = state.block
            if (!isObstructive(pos, block) || isWatched(block)) continue
            val hardness = try {
                block.getBlockHardness(world, pos)
            } catch (_: Throwable) {
                -1f
            }
            if (hardness < 0f) continue
            val dist = eyes.squareDistanceTo(hitVec)
            if (dist > rangeSq) continue
            if (best == null || hardness < bestHardness || (hardness == bestHardness && dist < best.distanceSq)) {
                best = BreakTarget(pos, hit.sideHit, hitVec, false, dist)
                bestHardness = hardness
            }
        }
        return best?.let { it to bestHardness }
    }

    private fun isObstructive(pos: BlockPos, block: Block): Boolean {
        val world = this.world ?: return false
        if (block.isAir(world, pos) || block is BlockLiquid || block === Blocks.fire) return false
        return block.getMaterial().blocksMovement()
    }

    private fun isTargetValid(t: BreakTarget, eyes: Vec3): Boolean {
        val world = this.world ?: return false
        val state = world.getBlockState(t.pos)
        val block = state.block
        if (block.isAir(world, t.pos)) return false
        if (t.isTarget) {
            if (!isWatched(block)) return false
        } else {
            if (isWatched(block) || !isObstructive(t.pos, block)) return false
        }
        if (eyes.squareDistanceTo(t.aimPoint) > (range + 1.5) * (range + 1.5)) return false
        if (!throughWalls && !mode.equals("Aggressive", true) && !isVisible(t.pos, t.aimPoint)) return false
        return true
    }

    /** Yield to KillAura while it has a target, and to Scaffold while it is actively bridging. */
    private fun shouldYield(): Boolean {
        val killAura = Oxygen.moduleManager.getModule("KillAura")
        if (killAura?.toggle == true && KillAura.target != null) return true
        val scaffold = Oxygen.moduleManager.getModule("Scaffold") as? Scaffold ?: return false
        return scaffold.toggle && scaffold.isBridging()
    }

    private fun requestRotation(t: BreakTarget) {
        val rotation = rotationTo(t.aimPoint)
        try {
            RotationManager.setRotations(
                rotation,
                rotationSpeed,
                RotationPriority.High,
                2
            )
        } catch (_: Throwable) {
        }
    }

    private fun isAimedAt(t: BreakTarget): Boolean {
        if (!rotate) return true
        val rot = RotationManager.getRotation()
        if (!throughWalls && !mode.equals("Aggressive", true)) {
            val hit = raycastBlock(rot, range + 1.5)
            if (hit != null && hit.blockPos == t.pos) return true
        }
        val desired = rotationTo(t.aimPoint)
        val dy = abs(MathHelper.wrapAngleTo180_float(desired.yaw - rot.yaw))
        val dp = abs(desired.pitch - rot.pitch)
        return dy <= 8f && dp <= 8f
    }

    private fun isVisible(pos: BlockPos, aimPoint: Vec3): Boolean {
        val hit = raycastTo(aimPoint, range + 2.0) ?: return false
        return hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && hit.blockPos == pos
    }

    private fun raycastTo(point: Vec3, maxRange: Double): MovingObjectPosition? {
        val player = this.player ?: return null
        val world = this.world ?: return null
        val eye = player.getPositionEyes(1f)
        val dx = point.xCoord - eye.xCoord
        val dy = point.yCoord - eye.yCoord
        val dz = point.zCoord - eye.zCoord
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist < 0.01) return null
        val reach = if (dist <= maxRange) dist + RAY_OVERSHOOT else maxRange
        val t = reach / dist
        val end = Vec3(eye.xCoord + dx * t, eye.yCoord + dy * t, eye.zCoord + dz * t)
        return world.rayTraceBlocks(eye, end, false, false, false)
    }

    private fun raycastBlock(rotation: Rotation, range: Double): MovingObjectPosition? {
        val player = this.player ?: return null
        val world = this.world ?: return null
        val eye = player.getPositionEyes(1f)
        val look = RotationUtils.getVectorForRotation(rotation)
        val end = eye.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range)
        return world.rayTraceBlocks(eye, end, false, false, false)
    }

    private fun rotationTo(point: Vec3): Rotation {
        val eye = mc.thePlayer.getPositionEyes(1f)
        val dx = point.xCoord - eye.xCoord
        val dy = point.yCoord - eye.yCoord
        val dz = point.zCoord - eye.zCoord
        val yaw = Math.toDegrees(atan2(dz, dx)) - 90.0
        val pitch = -Math.toDegrees(atan2(dy, sqrt(dx * dx + dz * dz)))
        return Rotation(yaw.toFloat(), pitch.toFloat())
    }

    private fun angleDifference(rotation: Rotation): Double {
        val player = this.player ?: return 0.0
        val dy = Math.abs(MathHelper.wrapAngleTo180_float(rotation.yaw - player.rotationYaw)).toDouble()
        val dp = Math.abs(rotation.pitch - player.rotationPitch).toDouble()
        return sqrt(dy * dy + dp * dp)
    }

    private fun faceAimPoint(pos: BlockPos, face: EnumFacing): Vec3 = Vec3(
        pos.x + 0.5 + face.frontOffsetX * 0.5,
        pos.y + 0.5 + face.frontOffsetY * 0.5,
        pos.z + 0.5 + face.frontOffsetZ * 0.5
    )

    private fun bedAimPoint(pos: BlockPos, face: EnumFacing): Vec3 {
        val cx = pos.x + 0.5
        val cy = pos.y + 0.5
        val cz = pos.z + 0.5
        if (face == EnumFacing.UP) {
            return Vec3(cx, pos.y + 0.5625, cz)
        }
        return Vec3(cx + face.frontOffsetX * 0.42, cy - 0.10, cz + face.frontOffsetZ * 0.42)
    }

    private fun closestFace(pos: BlockPos, eyes: Vec3): EnumFacing {
        var best = EnumFacing.UP
        var bestDist = Double.MAX_VALUE
        val cx = pos.x + 0.5
        val cy = pos.y + 0.5
        val cz = pos.z + 0.5
        for (face in EnumFacing.values()) {
            val px = cx + face.frontOffsetX * 0.5
            val py = cy + face.frontOffsetY * 0.5
            val pz = cz + face.frontOffsetZ * 0.5
            val dist = eyes.squareDistanceTo(Vec3(px, py, pz))
            if (dist < bestDist) {
                bestDist = dist
                best = face
            }
        }
        return best
    }

    private fun closestFaceAimPoint(pos: BlockPos, eyes: Vec3): Vec3 {
        val face = closestFace(pos, eyes)
        return Vec3(
            pos.x + 0.5 + face.frontOffsetX * 0.5,
            pos.y + 0.5 + face.frontOffsetY * 0.5,
            pos.z + 0.5 + face.frontOffsetZ * 0.5
        )
    }

    private fun isOpenBlock(pos: BlockPos): Boolean {
        val world = this.world ?: return true
        val state = world.getBlockState(pos)
        val block = state.block
        if (block.isAir(world, pos) || block is BlockLiquid || block === Blocks.fire) return true
        if (block === Blocks.tallgrass || block === Blocks.deadbush ||
            block === Blocks.yellow_flower || block === Blocks.red_flower ||
            block === Blocks.brown_mushroom || block === Blocks.red_mushroom ||
            block === Blocks.vine || block === Blocks.torch || block === Blocks.redstone_torch ||
            block === Blocks.ladder || block === Blocks.iron_bars ||
            block === Blocks.glass_pane || block === Blocks.stained_glass_pane ||
            block === Blocks.tripwire || block === Blocks.tripwire_hook ||
            block === Blocks.rail || block === Blocks.golden_rail ||
            block === Blocks.detector_rail || block === Blocks.activator_rail ||
            block === Blocks.snow_layer || block === Blocks.waterlily || block === Blocks.flower_pot
        ) return true
        return block is BlockChest || block is BlockDoor || block is BlockTrapDoor ||
                block is BlockFence || block is BlockFenceGate || block is BlockWall || block is BlockStairs
    }

    private companion object {
        private const val RAY_OVERSHOOT = 0.05
    }
}
