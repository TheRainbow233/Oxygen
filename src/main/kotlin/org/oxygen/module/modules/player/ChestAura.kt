package org.oxygen.module.modules.player

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.MotionEvent
import org.oxygen.event.events.UpdateEvent
import org.oxygen.event.events.WorldChangeEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.module.modules.combat.KillAura
import org.oxygen.module.modules.world.Scaffold
import org.oxygen.utils.ChestStealerUtils
import org.oxygen.utils.InventoryActionLock
import org.oxygen.utils.other.ServerUtils
import org.oxygen.utils.rotation.Rotation
import org.oxygen.utils.rotation.RotationManager
import org.oxygen.utils.rotation.RotationPriority
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.block.BlockChest
import net.minecraft.block.BlockEnderChest
import net.minecraft.client.gui.inventory.GuiChest
import net.minecraft.inventory.ContainerChest
import net.minecraft.tileentity.TileEntityChest
import net.minecraft.tileentity.TileEntityEnderChest
import net.minecraft.util.BlockPos
import net.minecraft.util.EnumFacing
import net.minecraft.util.MathHelper
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

@ModuleInfo(name = "ChestAura", category = Category.Player)
class ChestAura : Module() {

    private val range by setting(NumberValue("Range", 4.5, 1.0, 8.0, 0.5))
    private val delay by setting(NumberValue("Delay", 200.0, 0.0, 2000.0, 50.0))
    private val noRepeat by setting(BooleanValue("NoRepeat", true))
    private val reopenDelay by setting(
        NumberValue("ReopenDelay", 5000.0, 0.0, 30000.0, 500.0, Setting.Visibility { !noRepeat })
    )
    private val fov by setting(NumberValue("FOV", 180.0, 10.0, 360.0, 10.0))
    private val rotate by setting(BooleanValue("Rotate", true))
    private val rotationSpeed by setting(
        NumberValue("RotationSpeed", 180.0, 10.0, 180.0, 10.0, Setting.Visibility { rotate })
    )
    private val throughWalls by setting(BooleanValue("ThroughWalls", false))
    private val chests by setting(BooleanValue("Chests", true))
    private val enderChests by setting(BooleanValue("EnderChests", false))
    private val swing by setting(BooleanValue("Swing", true))
    private val closeEmpty by setting(BooleanValue("CloseEmpty", true))
    private val closeDelay by setting(
        NumberValue("CloseDelay", 600.0, 100.0, 3000.0, 100.0, Setting.Visibility { closeEmpty })
    )

    private data class ChestTarget(
        val pos: BlockPos,
        val face: EnumFacing,
        val hit: Vec3,
        val center: Vec3,
        val distanceSq: Double
    )

    private data class PendingOpen(val pos: BlockPos, val at: Long)

    private val openTimer = DelayTimer()
    private val emptyTimer = DelayTimer()
    private val openedAt = HashMap<BlockPos, Long>()
    private val visited = HashSet<BlockPos>()
    private var pending: PendingOpen? = null
    private var openedByAura = false
    private var chestOpenSeen = false
    private var target: ChestTarget? = null
    private var selectedAt = 0L

    override fun onEnable() {
        openTimer.reset(1000L)
        emptyTimer.reset()
        resetState()
    }

    override fun onDisable() {
        resetState()
        InventoryActionLock.clearOwner(this)
    }

    @EventTarget
    private fun onWorldChange(event: WorldChangeEvent) {
        clearOpened()
        resetState()
    }

    private fun resetState() {
        target = null
        selectedAt = 0L
        pending = null
        openedByAura = false
        chestOpenSeen = false
    }

    private fun clearOpened() {
        openedAt.clear()
        visited.clear()
    }

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        if (!inGame || ServerUtils.isServerLobby()) return
        val player = this.player ?: return
        if (!player.isEntityAlive || player.capabilities.isCreativeMode) return
        val now = System.currentTimeMillis()

        val container = player.openContainer
        if (container is ContainerChest) {
            chestOpenSeen = true
            if (openedByAura) {
                pending?.let {
                    markVisited(it.pos)
                    pending = null
                }
                if (mc.currentScreen is GuiChest) {
                    mc.displayGuiScreen(null)
                }
                if (ChestStealerUtils.loot(container, player)) {
                    emptyTimer.reset()
                } else if (closeEmpty && ChestStealerUtils.shouldClose(container) && emptyTimer.hasPassed(closeDelay)) {
                    player.closeScreen()
                    emptyTimer.reset()
                    openedByAura = false
                }
            }
            target = null
            return
        }
        if (chestOpenSeen) {
            chestOpenSeen = false
            openedByAura = false
            pending = null
        }

        val wait = pending
        if (wait != null) {
            if (now - wait.at <= pendingTimeout()) {
                target = null
                return
            }
            pending = null
            openedByAura = false
        }
        if (currentScreen != null) {
            target = null
            return
        }
        if (player.isUsingItem) {
            target = null
            return
        }
        if (shouldYield()) {
            target = null
            return
        }

        val current = target
        if (current != null && !isTargetValid(current)) {
            target = null
        }
        if (target == null && openTimer.hasPassed(delay)) {
            target = scanTarget(player)
            selectedAt = now
        }

        val t = target ?: return
        if (rotate) {
            try {
                RotationManager.setRotations(rotationTo(t.center), rotationSpeed, RotationPriority.High, 10)
            } catch (_: Throwable) {
            }
        }
    }

    @EventTarget
    fun onMotion(event: MotionEvent) {
        if (event.motionType != MotionEvent.MotionType.POST) return
        val player = this.player ?: return
        if (currentScreen != null || pending != null || !InventoryActionLock.canAct(this)) return
        if (shouldYield()) return

        val t = target ?: return
        if (!isTargetValid(t)) {
            target = null
            return
        }
        if (System.currentTimeMillis() - selectedAt < SELECT_DELAY_MS) return
        if (rotate && !isAimed(t)) return
        if (player.isUsingItem) return
        if (player.isSneaking && player.heldItem != null) return

        val world = this.world ?: return
        val ok = try {
            mc.playerController.onPlayerRightClick(player, world, player.heldItem, t.pos, t.face, t.hit)
        } catch (_: Throwable) {
            false
        }
        if (!ok) {
            target = null
            return
        }
        if (swing) {
            player.swingItem()
        }
        markOpened(t.pos)
        pending = PendingOpen(t.pos, System.currentTimeMillis())
        openedByAura = true
        openTimer.reset()
        emptyTimer.reset()
        InventoryActionLock.markAction(this)
        target = null
    }

    /** Yield to KillAura while it has a target, and to Scaffold while it is actively bridging. */
    private fun shouldYield(): Boolean {
        val killAura = Oxygen.moduleManager.getModule("KillAura")
        if (killAura?.toggle == true && KillAura.target != null) return true
        val scaffold = Oxygen.moduleManager.getModule("Scaffold") as? Scaffold ?: return false
        return scaffold.toggle && scaffold.isBridging()
    }

    /** How long to wait for the server's open-window answer; slow links need longer than LAN. */
    private fun pendingTimeout(): Long {
        var ping = 0
        try {
            val info = mc.netHandler?.getPlayerInfo(mc.thePlayer?.uniqueID)
            if (info != null) ping = info.responseTime
        } catch (_: Throwable) {
        }
        return maxOf(400L, minOf(1500L, 2L * ping + 200L))
    }

    private fun scanTarget(player: net.minecraft.client.entity.EntityPlayerSP): ChestTarget? {
        val world = this.world ?: return null
        val eyes = player.getPositionEyes(1f)
        val reach = minOf(range, SERVER_REACH).toDouble()
        val reachSq = reach * reach
        val cooldown = if (noRepeat) RETRY_COOLDOWN_MS else reopenDelay.toLong()
        val now = System.currentTimeMillis()
        var best: ChestTarget? = null

        for (tile in world.loadedTileEntityList) {
            val pos: BlockPos
            if (chests && tile is TileEntityChest) {
                pos = tile.pos
            } else if (enderChests && tile is TileEntityEnderChest) {
                pos = tile.pos
            } else {
                continue
            }
            if (!isContainerBlock(pos)) continue
            if (noRepeat && pos in visited) continue
            val opened = openedAt[pos] ?: 0L
            if (opened > 0L && now - opened < cooldown) continue

            val feetSq = player.getDistanceSqToCenter(pos)
            if (feetSq > reachSq) continue
            val center = Vec3(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)
            if (fov < 359.5 && angleDifference(rotationTo(center)) > fov) continue

            val candidate = resolveTarget(pos, center, eyes, feetSq) ?: continue
            val current = best
            if (current == null || candidate.distanceSq < current.distanceSq) {
                best = candidate
            }
        }
        return best
    }

    private fun resolveTarget(pos: BlockPos, center: Vec3, eyes: Vec3, distanceSq: Double): ChestTarget? {
        val world = this.world ?: return null
        val trace = world.rayTraceBlocks(eyes, center, false, true, false)
        if (trace != null && trace.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK && trace.blockPos == pos) {
            val face = trace.sideHit ?: EnumFacing.UP
            val hit = trace.hitVec ?: faceAimPoint(pos, face)
            return ChestTarget(pos, face, hit, center, distanceSq)
        }
        if (!throughWalls) return null
        val face = EnumFacing.getFacingFromVector(
            (eyes.xCoord - center.xCoord).toFloat(),
            (eyes.yCoord - center.yCoord).toFloat(),
            (eyes.zCoord - center.zCoord).toFloat()
        )
        return ChestTarget(pos, face, faceAimPoint(pos, face), center, distanceSq)
    }

    private fun isTargetValid(t: ChestTarget): Boolean {
        val player = this.player ?: return false
        val world = this.world ?: return false
        if (!isContainerBlock(t.pos)) return false
        if (noRepeat && t.pos in visited) return false
        val reach = minOf(range, SERVER_REACH).toDouble()
        if (player.getDistanceSqToCenter(t.pos) > reach * reach) return false
        if (!throughWalls) {
            val trace = world.rayTraceBlocks(player.getPositionEyes(1f), t.center, false, true, false)
            if (trace == null || trace.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || trace.blockPos != t.pos) {
                return false
            }
        }
        return true
    }

    private fun isContainerBlock(pos: BlockPos): Boolean {
        val block = this.world?.getBlockState(pos)?.block ?: return false
        return (chests && block is BlockChest) || (enderChests && block is BlockEnderChest)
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
        val dy = abs(MathHelper.wrapAngleTo180_float(rotation.yaw - player.rotationYaw)).toDouble()
        val dp = abs(rotation.pitch - player.rotationPitch).toDouble()
        return sqrt(dy * dy + dp * dp)
    }

    private fun isAimed(t: ChestTarget): Boolean {
        val current = RotationManager.getRotation()
        val desired = rotationTo(t.center)
        val dy = abs(MathHelper.wrapAngleTo180_float(desired.yaw - current.yaw))
        val dp = abs(desired.pitch - current.pitch)
        return dy <= 8f && dp <= 8f
    }

    private fun faceAimPoint(pos: BlockPos, face: EnumFacing): Vec3 = Vec3(
        pos.x + 0.5 + face.frontOffsetX * 0.5,
        pos.y + 0.5 + face.frontOffsetY * 0.5,
        pos.z + 0.5 + face.frontOffsetZ * 0.5
    )

    companion object {
        /** 1.8.9 server rejects block use beyond 8.0 from the player's feet to block center. */
        private const val SERVER_REACH = 7.99
        private const val SELECT_DELAY_MS = 50L
        private const val RETRY_COOLDOWN_MS = 1500L

        @JvmStatic
        fun isLootingActive(): Boolean {
            val module = Oxygen.moduleManager.getModule("ChestAura") as? ChestAura ?: return false
            return module.toggle && module.openedByAura
        }
    }

    private fun markOpened(pos: BlockPos) {
        val now = System.currentTimeMillis()
        if (openedAt.size > 512) {
            openedAt.clear()
        }
        openedAt[pos] = now
        val block = this.world?.getBlockState(pos)?.block ?: return
        if (block !is BlockChest) return
        for (face in EnumFacing.values()) {
            if (face.axis == EnumFacing.Axis.Y) continue
            val adjacent = pos.offset(face)
            if (this.world?.getBlockState(adjacent)?.block == block) {
                openedAt[adjacent] = now
            }
        }
    }

    private fun markVisited(pos: BlockPos) {
        visited.add(pos)
        val block = this.world?.getBlockState(pos)?.block ?: return
        if (block !is BlockChest) return
        for (face in EnumFacing.values()) {
            if (face.axis == EnumFacing.Axis.Y) continue
            val adjacent = pos.offset(face)
            if (this.world?.getBlockState(adjacent)?.block == block) {
                visited.add(adjacent)
            }
        }
    }
}
