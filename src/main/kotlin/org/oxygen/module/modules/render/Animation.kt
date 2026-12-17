package org.oxygen.module.modules.render

import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.ModeValue

@ModuleInfo(name = "Animation", category = Category.Render, noSetEnable = true)
class Animation: Module() {
    val mode = setting(ModeValue("Mode", "Normal", arrayOf("Normal", "Exhi", "Sigma", "1.7")))
}