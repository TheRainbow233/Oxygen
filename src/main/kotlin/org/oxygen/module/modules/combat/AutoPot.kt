package org.oxygen.module.modules.combat

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.MotionEvent
import org.oxygen.event.events.MoveEvent
import org.oxygen.event.events.TickEvent
import org.oxygen.injection.mixins.IPlayerControllerMP
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.modules.combat.KillAura.Companion.target
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.InvUtils
import org.oxygen.utils.MoveUtils
import org.oxygen.utils.block.BlockUtils.isInLiquid
import org.oxygen.utils.timer.DelayTimer
import net.minecraft.block.BlockGlass
import net.minecraft.inventory.ContainerChest
import net.minecraft.item.ItemPotion
import net.minecraft.item.ItemStack
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement
import net.minecraft.potion.Potion

@ModuleInfo(name = "AutoPot", category = Category.Combat)
class AutoPot : Module() {
    private var jumping = false
    private var rotated = false

    private val health = setting(NumberValue("Health", 13.0, 1.0, 20.0, 1.0))
    private val delay = setting(NumberValue("Delay", 500.0, 100.0, 1500.0, 50.0))
    private val jump = setting(BooleanValue("Jump", false))
    private val regen = setting(BooleanValue("RegenPot", true))
    private val heal = setting(BooleanValue("HealPot", true))
    private val speed = setting(BooleanValue("SpeedPot", false))
    private val nofrog = setting(BooleanValue("NoFrog", true))
    private val hvh = setting(BooleanValue("HVH", false))

    private val timer = DelayTimer()
    private val cooldown = DelayTimer()

    private var lastPottedSlot = 0

    @EventTarget
    private fun onMove(event: MoveEvent) {
        if (this.jumping) {
            this.mc.thePlayer.motionX = 0.0
            this.mc.thePlayer.motionZ = 0.0
            event.x = 0.0
            event.z = 0.0

            if (cooldown.hasPassed(100.0) && this.mc.thePlayer.onGround) {
                this.jumping = false
            }
        }
    }

    @EventTarget
    private fun onMove(em: MotionEvent) {
        if (em.motionType == MotionEvent.MotionType.PRE) {
            if (MoveUtils.getBlockUnderPlayer(mc.thePlayer, 0.01) is BlockGlass || !MoveUtils.isOnGround(0.01)) {
                timer.reset()
                return
            }

            if (mc.thePlayer.openContainer != null) {
                if (mc.thePlayer.openContainer is ContainerChest) {
                    timer.reset()
                    return
                }
            }

            if (target != null && !this.hvh.value) {
                rotated = false
                timer.reset()
                return
            }

            val potSlot = this.potFromInventory
            if (potSlot != -1 && timer.hasPassed(delay.value)) {
                if (jump.value && !isInLiquid()) {
                    em.pitch = -89.5f

                    this.jumping = true
                    if (this.mc.thePlayer.onGround) {
                        this.mc.thePlayer.jump()
                        cooldown.reset()
                    }
                } else {
                    em.pitch = -89.5f
                }

                rotated = true
            }
        }
        if (em.motionType == MotionEvent.MotionType.POST) {
            if (!rotated && !this.hvh.value) return

            rotated = false

            val potSlot = this.potFromInventory
            if (potSlot != -1 && timer.hasPassed(delay.value) && mc.thePlayer.isCollidedVertically) {
                val prevSlot = mc.thePlayer.inventory.currentItem
                if (potSlot < 9) {
                    val controller = mc.playerController as IPlayerControllerMP
                    mc.thePlayer.inventory.currentItem = potSlot
                    controller.`oxygen$syncCurrentPlayItem`()

                    mc.thePlayer.sendQueue.addToSendQueue(
                        C08PacketPlayerBlockPlacement(mc.thePlayer.inventory.getCurrentItem())
                    )

                    mc.thePlayer.inventory.currentItem = prevSlot
                    controller.`oxygen$syncCurrentPlayItem`()

                    timer.reset()

                    this.lastPottedSlot = potSlot
                }
            }
        }
    }

    @EventTarget
    private fun onMove(event: TickEvent) {
        if (this.mc.currentScreen != null) return

        val potSlot = this.potFromInventory
        if (potSlot > 8 && this.mc.thePlayer.ticksExisted % 4 == 0) {
            this.swap(potSlot, InvUtils.findEmptySlot(this.lastPottedSlot))
        }
    }

    private fun swap(slot: Int, hotbarNum: Int) {
        this.mc.playerController.windowClick(
            this.mc.thePlayer.inventoryContainer.windowId, slot, hotbarNum, 2,
            this.mc.thePlayer
        )
    }

    private val potFromInventory: Int
        get() {
            for (i in 0..35) {
                if (mc.thePlayer.inventory.mainInventory[i] != null) {
                    val stack = mc.thePlayer.inventory.mainInventory[i]
                    val item = stack.item

                    if (item !is ItemPotion) {
                        continue
                    }

                    val pot = item

                    if (!ItemPotion.isSplash(stack.metadata)) {
                        continue
                    }

                    val effects = pot.getEffects(stack)

                    for (effect in effects) {
                        if (mc.thePlayer.health < health.value && ((heal.value && effect.potionID == Potion.heal.id) || (regen.value && effect.getPotionID() == Potion.regeneration.id && !hasEffect(
                                Potion.regeneration.id
                            )))
                        ) return i
                    }
                }
            }

            for (i in 0..35) {
                if (this.mc.thePlayer.inventory.mainInventory[i] != null) {
                    val stack = this.mc.thePlayer.inventory.mainInventory[i]
                    val item = stack.item

                    if (item !is ItemPotion) {
                        continue
                    }

                    val effects = item.getEffects(stack)

                    for (effect in effects) {
                        if (effect.potionID == Potion.moveSpeed.id && speed.value
                            && !hasEffect(Potion.moveSpeed.id)
                        ) if (!stack.displayName.contains("\u00a7a") || !nofrog.value) return i
                    }
                }
            }

            return -1
        }

    fun isNeededPotion(stack: ItemStack): Boolean {
        val item = stack.item
        if (item !is ItemPotion) return false
        val splash = ItemPotion.isSplash(stack.metadata)
        for (effect in item.getEffects(stack)) {
            val id = effect.potionID
            if (id == Potion.heal.id && heal.value && splash) return true
            if (id == Potion.regeneration.id && regen.value && splash) return true
            if (id == Potion.moveSpeed.id && speed.value &&
                (!stack.displayName.contains("\u00a7a") || !nofrog.value)
            ) return true
        }
        return false
    }

    private fun hasEffect(potionId: Int): Boolean {
        for (item in mc.thePlayer.activePotionEffects) {
            if (item.potionID == potionId) return true
        }
        return false
    }
}
