package org.oxygen.module.modules.combat

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.AttackEvent
import org.oxygen.event.events.PacketEvent
import org.oxygen.event.events.UpdateEvent
import org.oxygen.event.events.WorldChangeEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import com.mojang.authlib.GameProfile
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.init.Blocks
import net.minecraft.init.Items
import net.minecraft.item.Item
import net.minecraft.item.ItemArmor
import net.minecraft.item.ItemStack
import net.minecraft.network.play.client.C02PacketUseEntity
import net.minecraft.network.play.server.S0BPacketAnimation
import net.minecraft.network.play.server.S13PacketDestroyEntities
import net.minecraft.network.play.server.S14PacketEntity
import net.minecraft.network.play.server.S20PacketEntityProperties
import kotlin.math.abs

@ModuleInfo(name = "AntiBot", category = Category.Combat)
class AntiBot : Module() {

    private val literalNpc by setting(BooleanValue("Literal NPC", false))
    private val notInTabList by setting(BooleanValue("Not In Tab List", false))

    private val invalidGround by setting(BooleanValue("Invalid Ground", true))
    private val invalidGroundVl by setting(
        NumberValue("Invalid Ground VL", 10.0, 1.0, 50.0, 1.0, { invalidGround })
    )

    private val alwaysInRadiusEnabled by setting(BooleanValue("Always In Radius", false))
    private val alwaysInRadiusRange by setting(
        NumberValue("Radius Range", 20.0, 5.0, 30.0, 1.0, { alwaysInRadiusEnabled })
    )

    private val ageCheck by setting(BooleanValue("Age Check", false))
    private val ageMinimum by setting(
        NumberValue("Age Minimum", 20.0, 0.0, 120.0, 1.0, { ageCheck })
    )

    private val armorCheck by setting(BooleanValue("Armor Check", false))

    private val nameCheck by setting(BooleanValue("Name Check", true))
    private val nameMinLength by setting(
        NumberValue("Name Min Length", 3.0, 1.0, 32.0, 1.0, { nameCheck })
    )
    private val nameMaxLength by setting(
        NumberValue("Name Max Length", 16.0, 1.0, 32.0, 1.0, { nameCheck })
    )

    private val conditionDuplicate by setting(BooleanValue("Duplicate", false))
    private val conditionNoGameMode by setting(BooleanValue("No Game Mode", true))
    private val conditionIllegalPitch by setting(BooleanValue("Illegal Pitch", true))
    private val conditionFakeEntityId by setting(BooleanValue("Fake Entity ID", true))
    private val conditionNeedHit by setting(BooleanValue("Need Hit", false))
    private val conditionIllegalHealth by setting(BooleanValue("Illegal Health", false))
    private val conditionSwung by setting(BooleanValue("Swung", false))
    private val conditionCritted by setting(BooleanValue("Critted", false))
    private val conditionAttributes by setting(BooleanValue("Attributes", false))

    private val flyingSet = HashMap<Int, Int>()
    private val notAlwaysInRadiusSet = HashSet<Int>()
    private val hitSet = HashSet<Int>()
    private val swungSet = HashSet<Int>()
    private val crittedSet = HashSet<Int>()
    private val attributesSet = HashSet<Int>()
    private val armorSet = HashSet<Int>()

    override fun onEnable() {
        displayName = "Custom"
        reset()
        super.onEnable()
    }

    override fun onDisable() {
        reset()
        super.onDisable()
    }

    @EventTarget
    private fun onWorldChange(event: WorldChangeEvent) {
        reset()
    }

    fun isBot(e: Entity): Boolean {
        if (!toggle) return false
        val player = this.player ?: return false
        if (e === player) return false
        if (e !is EntityPlayer) return false
        return checkBot(e)
    }

    private fun checkBot(entity: EntityPlayer): Boolean {
        if (literalNpc && isMissingFromPlayerList(entity)) {
            return true
        }

        if (notInTabList && isMissingFromPlayerList(entity)) {
            return true
        }

        val id = entity.entityId

        if (invalidGround && isInvalidGround(id)) return true
        if (alwaysInRadiusEnabled && !notAlwaysInRadiusSet.contains(id)) return true
        if (ageCheck && entity.ticksExisted < ageMinimum.toInt()) return true
        if (armorCheck && armorSet.contains(id)) return true
        if (nameCheck && hasInvalidName(entity)) return true

        if (conditionDuplicate && isADuplicate(entity.gameProfile)) return true
        if (conditionNoGameMode && hasNoGameMode(entity)) return true
        if (conditionIllegalPitch && abs(entity.rotationPitch) > 90.0f) return true
        if (conditionFakeEntityId && (id < 0 || id > 1_000_000_000)) return true
        if (conditionNeedHit && !hitSet.contains(id)) return true
        if (conditionIllegalHealth) {
            val player = mc.thePlayer
            if (player != null && entity.health > player.maxHealth) return true
        }
        if (conditionSwung && !swungSet.contains(id)) return true
        if (conditionCritted && !crittedSet.contains(id)) return true
        if (conditionAttributes && !attributesSet.contains(id)) return true

        return false
    }

    @EventTarget
    private fun onPacket(event: PacketEvent) {
        val packet = event.packet

        if (event.packetType == PacketEvent.PacketType.Send) {
            if (packet is C02PacketUseEntity && packet.action == C02PacketUseEntity.Action.ATTACK) {
                runOnClientThread {
                    val world = this.world ?: return@runOnClientThread
                    val entity = packet.getEntityFromWorld(world) ?: return@runOnClientThread
                    hitSet.add(entity.entityId)
                }
            }
            return
        }
        if (event.packetType != PacketEvent.PacketType.Recieve) return

        when (packet) {
            is S14PacketEntity -> {
                if (invalidGround) {
                    runOnClientThread { handleMove(packet) }
                }
            }
            is S0BPacketAnimation -> {
                runOnClientThread {
                    when (packet.animationType) {
                        0 -> swungSet.add(packet.entityID)
                        4, 5 -> crittedSet.add(packet.entityID)
                    }
                }
            }
            is S20PacketEntityProperties -> {
                runOnClientThread { attributesSet.add(packet.entityId) }
            }
            is S13PacketDestroyEntities -> {
                runOnClientThread {
                    for (id in packet.entityIDs) {
                        attributesSet.remove(id)
                        flyingSet.remove(id)
                        hitSet.remove(id)
                        notAlwaysInRadiusSet.remove(id)
                        armorSet.remove(id)
                        swungSet.remove(id)
                        crittedSet.remove(id)
                    }
                }
            }
        }
    }

    @EventTarget
    private fun onAttack(event: AttackEvent) {
        hitSet.add(event.entity.entityId)
    }

    @EventTarget
    private fun onUpdate(event: UpdateEvent) {
        displayName = "Custom"
        val world = this.world ?: return
        val player = this.player ?: return

        val range = alwaysInRadiusRange
        val rangeSq = range * range

        for (entity in world.playerEntities) {
            if (entity === player) continue
            val id = entity.entityId

            if (alwaysInRadiusEnabled) {
                if (player.getDistanceSqToEntity(entity) > rangeSq) {
                    notAlwaysInRadiusSet.add(id)
                }
            }

            if (armorCheck && !isValidArmor(entity)) {
                armorSet.add(id)
            }
        }

        if (armorSet.isNotEmpty()) {
            armorSet.removeAll { id ->
                val entity = world.getEntityByID(id)
                entity !is EntityPlayer || isValidArmor(entity)
            }
        }
    }

    private fun runOnClientThread(block: () -> Unit) {
        val runnable = Runnable {
            if (!toggle) return@Runnable
            if (!inGame) return@Runnable
            block()
        }
        mc.addScheduledTask(runnable)
    }

    private fun handleMove(packet: S14PacketEntity) {
        if (!invalidGround) return
        val hasPosition = packet is S14PacketEntity.S15PacketEntityRelMove ||
                packet is S14PacketEntity.S17PacketEntityLookMove
        if (!hasPosition) return

        val world = this.world ?: return
        val entity = packet.getEntity(world) ?: return
        val id = entity.entityId
        val currentVl = flyingSet[id] ?: 0

        if (entity.onGround && entity.prevPosY != entity.posY) {
            flyingSet[id] = currentVl + 1
        } else if (!entity.onGround && currentVl > 0) {
            val newVl = currentVl / 2
            if (newVl <= 0) flyingSet.remove(id) else flyingSet[id] = newVl
        }
    }

    private fun isInvalidGround(entityId: Int): Boolean =
        (flyingSet[entityId] ?: 0) >= invalidGroundVl.toInt()

    private fun hasInvalidName(entity: EntityPlayer): Boolean {
        val name = entity.name
        if (name.length < nameMinLength.toInt() || name.length > nameMaxLength.toInt()) return true
        for (c in name) {
            if (!isVanillaChar(c)) return true
        }
        return false
    }

    private fun isValidArmor(entity: EntityPlayer): Boolean {
        if (!isValidArmorItem(entity.getCurrentArmor(3), 0, isHead = true)) return false
        if (!isValidArmorItem(entity.getCurrentArmor(2), 1, isHead = false)) return false
        if (!isValidArmorItem(entity.getCurrentArmor(1), 2, isHead = false)) return false
        if (!isValidArmorItem(entity.getCurrentArmor(0), 3, isHead = false)) return false
        return true
    }

    private fun isValidArmorItem(stack: ItemStack?, armorType: Int, isHead: Boolean): Boolean {
        if (stack == null || stack.stackSize <= 0) return true
        val item = stack.item
        if (item is ItemArmor) {
            return item.armorType == armorType
        }
        if (isHead) {
            return item === Items.skull || item === Item.getItemFromBlock(Blocks.pumpkin)
        }
        return false
    }

    private fun isMissingFromPlayerList(player: EntityPlayer): Boolean {
        val sendQueue = mc.thePlayer?.sendQueue ?: return false
        return sendQueue.getPlayerInfo(player.uniqueID) == null
    }

    private fun isADuplicate(profile: GameProfile): Boolean {
        val world = this.world ?: return false
        if (player == null) return false
        var count = 0
        for (other in world.playerEntities) {
            val otherProfile = other.gameProfile
            if (otherProfile.name == profile.name && otherProfile.id != profile.id) count++
        }
        return count == 1
    }

    private fun hasNoGameMode(entity: EntityPlayer): Boolean {
        val info = mc.thePlayer?.sendQueue?.getPlayerInfo(entity.uniqueID) ?: return false
        return info.gameType == null
    }

    private fun reset() {
        flyingSet.clear()
        notAlwaysInRadiusSet.clear()
        hitSet.clear()
        swungSet.clear()
        crittedSet.clear()
        attributesSet.clear()
        armorSet.clear()
    }

    private companion object {
        fun isVanillaChar(c: Char): Boolean =
            (c in '0'..'9') || (c in 'a'..'z') || (c in 'A'..'Z') || c == '_'
    }
}
