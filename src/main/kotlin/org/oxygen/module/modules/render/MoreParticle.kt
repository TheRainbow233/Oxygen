package org.oxygen.module.modules.render

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.AttackEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.NumberValue
import net.minecraft.util.EnumParticleTypes

@ModuleInfo(name = "MoreParticle", category = Category.Render)
class MoreParticle : Module() {
    private val crackSize by setting(NumberValue("CrackSize", 2.0, 0.0, 10.0, 1.0))
    private val crit by setting(BooleanValue("CritParticle", true))
    private val normal by setting(BooleanValue("NormalParticle", true))

    @EventTarget
    private fun onEvent(attackEvent: AttackEvent) {
        var index = 0
        while (index < crackSize) {
            if (crit) {
                mc.effectRenderer.emitParticleAtEntity(attackEvent.entity, EnumParticleTypes.CRIT)
            }
            if (normal) {
                mc.effectRenderer.emitParticleAtEntity(attackEvent.entity, EnumParticleTypes.CRIT_MAGIC)
            }
            ++index
        }
    }
}
