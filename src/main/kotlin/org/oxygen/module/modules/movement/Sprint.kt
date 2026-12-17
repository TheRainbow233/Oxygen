package org.oxygen.module.modules.movement

import org.oxygen.Oxygen
import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.modules.combat.KeepSprint
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.AttackEvent
import org.oxygen.module.modules.world.Scaffold
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue

@ModuleInfo(name = "Sprint", category = Category.Movement)
class Sprint : Module() {

    val attackPass by setting(BooleanValue("AttackPass", true))
    val scaffoldPass by setting(BooleanValue("ScaffoldPass", true))
    val attackcooldown by setting(NumberValue("AttackCooldown", 2.0, 1.0, 20.0, 1.0))

    var hasAttack: Boolean = false;
    var attackTimer: Int = 0

    @EventTarget
    private fun onAttack(event: AttackEvent) {
        if (attackPass) {
            hasAttack = true
            attackTimer = attackcooldown.toInt()
        }
    }

    @EventTarget
    private fun onUpdate(event: UpdateEvent) {
        if (hasAttack) {
            if (!KeepSprint.isActive() && mc.thePlayer.isSprinting) {
                mc.thePlayer.isSprinting = false
            }
            if (--attackTimer <= 0) {
                hasAttack = false
            }
            return
        }

        val scaffold = Oxygen.moduleManager.getModule(Scaffold::class.java) as Scaffold
        if (scaffoldPass && scaffold.toggle) {
            if (mc.thePlayer.isSprinting) {
                mc.thePlayer.isSprinting = false
            }
            return
        }

        val shouldSprint = mc.thePlayer.moveForward > 0.0F &&
                !mc.thePlayer.isSneaking &&
                !mc.thePlayer.isCollidedHorizontally

        if (mc.thePlayer.isSprinting != shouldSprint) {
            mc.thePlayer.isSprinting = shouldSprint
        }
    }
}
