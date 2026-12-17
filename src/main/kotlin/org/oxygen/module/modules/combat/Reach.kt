package org.oxygen.module.modules.combat

import org.oxygen.module.setting.NumberValue
import org.oxygen.Oxygen
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo

@ModuleInfo(name = "Reach", category = Category.Combat)
object Reach : Module() {

    var numberValue by setting(NumberValue("Reach", 3.0, 3.0, 6.0, 0.1))

    @JvmStatic
    fun getReach(): Float {
        return if (Oxygen.moduleManager.getModule(this.javaClass)!!.toggle) numberValue.toFloat() else 3.0f
    }
}