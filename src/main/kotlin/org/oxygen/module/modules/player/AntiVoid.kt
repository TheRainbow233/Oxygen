package org.oxygen.module.modules.player

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.PacketEvent
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.modules.movement.Fly
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.utils.Message
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.block.material.Material
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.network.play.client.C03PacketPlayer
import net.minecraft.network.play.server.S08PacketPlayerPosLook
import net.minecraft.util.AxisAlignedBB
import net.minecraft.util.BlockPos
import net.minecraft.world.World
import kotlin.math.floor
import kotlin.math.max

@ModuleInfo(name = "AntiVoid", category = Category.Player)
class AntiVoid : Module() {

    companion object {
        private const val BLINK_HOLD_TICKS = 3

        private const val SCAN_DEPTH = 64
    }

    private val mode by setting(ModeValue("Mode", "Blink", arrayOf("Blink", "Callback")))
    private val voidLevel by setting(NumberValue("VoidLevel", 0.0, -256.0, 320.0, 1.0))
    private val predictTicks by setting(
        NumberValue("PredictTicks", 20.0, 1.0, 40.0, 1.0, Setting.Visibility { mode == "Blink" })
    )
    private val pullbackTime by setting(
        NumberValue("PullbackTime", 1500.0, 1000.0, 2000.0, 100.0, Setting.Visibility { mode == "Callback" })
    )
    private val notify by setting(BooleanValue("Notify", true))

    private var holding = false
    private var heldTicks = 0

    private var hasRescue = false
    private var rescueX = 0.0
    private var rescueY = 0.0
    private var rescueZ = 0.0

    private val pullbackTimer = DelayTimer()
    private val scanPos = BlockPos.MutableBlockPos()

    override fun onEnable() {
        resetState()
    }

    override fun onDisable() {
        resetState()
    }

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        val player = this.player ?: return
        if (!inWorld) return
        if (player.ticksExisted <= 20) {
            release()
            return
        }
        if (isExempt()) {
            release()
            return
        }

        if (player.onGround) {
            rememberSafePosition(player)
        }

        if (mode == "Callback") {
            handleCallback(player)
            return
        }

        if (player.onGround && hasGroundBelowToVoidLine(player)) {
            release()
            return
        }

        val mustHold = isPredictingFall(player) && hasRescue && !hasGroundBelowToVoidLine(player)
        if (!mustHold) {
            release()
            return
        }

        holding = true
        if (++heldTicks < BLINK_HOLD_TICKS) {
            return
        }
        rescue(player)
    }

    @EventTarget
    fun onPacket(event: PacketEvent) {
        if (event.packetType == PacketEvent.PacketType.Send) {
            if (holding && event.packet is C03PacketPlayer) {
                event.isCancelled = true
            }
            return
        }
        if (event.packet is S08PacketPlayerPosLook) {
            holding = false
            heldTicks = 0
            hasRescue = false
            pullbackTimer.reset()
        }
    }

    private fun handleCallback(player: EntityPlayerSP) {
        if (hasGroundBelowToVoidLine(player)) {
            pullbackTimer.reset()
            return
        }
        if (!hasRescue || !isPredictingFall(player)) {
            return
        }
        if (!pullbackTimer.hasPassed(pullbackTime)) {
            return
        }
        rescue(player)
    }

    private fun isPredictingFall(player: EntityPlayerSP): Boolean {
        val world = this.world ?: return false
        val ticks = predictTicks.toInt()
        val startY = player.posY
        val base = player.entityBoundingBox

        var x = player.posX
        var y = startY
        var z = player.posZ
        var motionX = player.motionX
        var motionY = player.motionY
        var motionZ = player.motionZ

        for (tick in 1..ticks) {
            motionY = (motionY - 0.08) * 0.98
            motionX *= 0.91
            motionZ *= 0.91
            x += motionX
            y += motionY
            z += motionZ
            if (y >= startY) {
                continue
            }
            val moved = base.offset(x - player.posX, y - player.posY, z - player.posZ)
            if (!hasGround(world, moved, y)) {
                return true
            }
        }
        return false
    }

    private fun hasGroundBelowToVoidLine(player: EntityPlayerSP): Boolean {
        val world = this.world ?: return true
        return hasGround(world, player.entityBoundingBox, player.posY)
    }

    private fun hasGround(world: World, box: AxisAlignedBB, feetY: Double): Boolean {
        val endY = floor(max(voidLevel, feetY - SCAN_DEPTH)).toInt()
        var y = floor(feetY - 0.02).toInt()
        if (y < endY) {
            return false
        }
        val minX = floor(box.minX + 1.0E-4).toInt()
        val maxX = floor(box.maxX - 1.0E-4).toInt()
        val minZ = floor(box.minZ + 1.0E-4).toInt()
        val maxZ = floor(box.maxZ - 1.0E-4).toInt()

        while (y >= endY) {
            for (x in minX..maxX) {
                for (z in minZ..maxZ) {
                    scanPos.set(x, y, z)
                    val state = world.getBlockState(scanPos)
                    val block = state.block
                    if (block.material === Material.air) continue
                    if (block.getCollisionBoundingBox(world, scanPos, state) != null) {
                        return true
                    }
                }
            }
            y--
        }
        return false
    }

    private fun isExempt(): Boolean {
        val player = this.player ?: return true
        if (player.isDead || player.isSpectator || player.capabilities.isFlying) {
            return true
        }
        if (player.isInWater || player.isInLava) {
            return true
        }
        val fly = Oxygen.moduleManager.getModule(Fly::class.java)
        if (fly != null && fly.toggle) {
            return true
        }
        if (Oxygen.moduleManager.getModule("Scaffold")?.toggle == true) {
            return true
        }
        return false
    }

    private fun rememberSafePosition(player: EntityPlayerSP) {
        rescueX = player.posX
        rescueY = player.posY
        rescueZ = player.posZ
        hasRescue = true
    }

    private fun rescue(player: EntityPlayerSP) {
        holding = false
        heldTicks = 0
        pullbackTimer.reset()
        player.setPosition(rescueX, rescueY, rescueZ)
        player.motionX = 0.0
        player.motionY = 0.0
        player.motionZ = 0.0
        player.fallDistance = 0f
        hasRescue = false
        if (notify) {
            Message.tellPlayer("AntiVoid", "已拉回安全位置")
        }
    }

    private fun release() {
        holding = false
        heldTicks = 0
    }

    private fun resetState() {
        release()
        hasRescue = false
        pullbackTimer.reset()
    }
}
