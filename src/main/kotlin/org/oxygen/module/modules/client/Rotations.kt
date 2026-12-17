package org.oxygen.module.modules.client

import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue

@ModuleInfo(name = "Rotations", category = Category.ClientSetting, noSetEnable = true)
object Rotations : Module() {
    val headValue by setting(BooleanValue("Head", true))
    val bodyValue by setting(BooleanValue("Body", true))

    val fullBodyValue by setting(BooleanValue("FullBody", false))
    val fixedValue by setting(ModeValue("SensitivityFixed", "New", arrayOf("None", "Old", "New")))
    val nanValue by setting(BooleanValue("NaNCheck", true))

    val smoothSpeed by setting(NumberValue("SmoothSpeed", 180.0, 0.0, 180.0, 10.0))
    val randomize by setting(BooleanValue("Randomize", true))
    val modifyCrosshair by setting(BooleanValue("ModifyCrosshair", true))
    val movementFix by setting(BooleanValue("MovementFix", true))
}
