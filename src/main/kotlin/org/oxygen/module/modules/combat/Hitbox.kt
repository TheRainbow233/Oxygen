package org.oxygen.module.modules.combat

import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.NumberValue

@ModuleInfo(name = "Hitbox", category = Category.Combat)
object Hitbox : Module() {

    var size by setting(NumberValue("Size", 0.25, 0.1, 1.0, 0.05))

    @EventTarget
    fun onUpdate(e: UpdateEvent) {
        displayName = "Size:$size"
    }

}