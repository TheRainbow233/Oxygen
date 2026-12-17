package org.oxygen.module.modules.combat

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.ClickMouseEvent
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.timer.TimeHelper
import net.minecraft.item.ItemSword
import java.util.*

@ModuleInfo(name = "AutoClicker", category = Category.Combat)
class AutoClicker : Module() {

    private val left = TimeHelper()
    private val right = TimeHelper()
    var random: Random = Random()

    var isDone: Boolean = true

    var timer: Int = 0

    var maxCps by setting(NumberValue("MaxCPS", 12.0, 1.0, 20.0, 1.0))
    var minCps by setting(NumberValue("MinCPS", 8.0, 1.0, 20.0, 1.0))
    var blockHit by setting(BooleanValue("BlockHit", false))
    var jitter by setting(BooleanValue("Jitter", false))

    override fun onEnable() {
        isDone = true
        timer = 0
    }

    override fun onDisable() {
        isDone = true
    }

    private val delay: Long
        get() = (this.maxCps + this.random.nextDouble()
                * (this.minCps - this.maxCps)).toLong()

    @EventTarget
    fun onUpdate(event: UpdateEvent) {
        if (player != null) {
            isClicking = false

            if (this.minCps > this.maxCps) {
                this.minCps = this.maxCps
            }

            if (mc.gameSettings.keyBindAttack.pressed && mc.thePlayer.isUsingItem) {
                this.swingItemNoPacket()
            }

            if (mc.gameSettings.keyBindAttack.pressed && !mc.thePlayer.isUsingItem) {
                if (this.left.isDelayComplete(1000 / this.delay.toDouble())) {
                    if (this.jitter) {
                        jitter(this.random)
                    }

                    mc.leftClickCounter = 0
                    mc.clickMouse()

                    isClicking = true
                    left.reset()
                }
            }
        }

        if (!isDone) {
            when (this.timer) {
                0 -> {
                    mc.gameSettings.keyBindUseItem.pressed = false
                }

                1, 2 -> {
                    mc.gameSettings.keyBindUseItem.pressed = true
                }

                3 -> {
                    mc.gameSettings.keyBindUseItem.pressed = false
                    isDone = true
                    this.timer = -1
                }
            }
            ++this.timer
        }
    }

    @EventTarget
    fun onUpdate(event: ClickMouseEvent) {
        val stack = mc.thePlayer.currentEquippedItem
        if (stack != null && this.blockHit) {
            if (stack.item is ItemSword && !mc.thePlayer.isUsingItem) {
                if (!isDone || this.timer > 0) return
                isDone = false
            }
        }
    }

    fun swingItemNoPacket() {
        if (!mc.thePlayer.isSwingInProgress || mc.thePlayer.swingProgressInt >= mc.thePlayer.getArmSwingAnimationEnd() / 2 || mc.thePlayer.swingProgressInt < 0) {
            mc.thePlayer.swingProgressInt = -1
            mc.thePlayer.isSwingInProgress = true
        }
    }

    fun jitter(rand: Random) {
        if (rand.nextBoolean()) {
            if (rand.nextBoolean()) {
                mc.thePlayer.rotationPitch -= (rand.nextFloat() * 0.6).toFloat()
            } else {
                mc.thePlayer.rotationPitch += (rand.nextFloat() * 0.6).toFloat()
            }
        } else if (rand.nextBoolean()) {
            mc.thePlayer.rotationYaw -= (rand.nextFloat() * 0.6).toFloat()
        } else {
            mc.thePlayer.rotationYaw += (rand.nextFloat() * 0.6).toFloat()
        }
    }

    companion object {
        var isClicking: Boolean = false
    }
}
