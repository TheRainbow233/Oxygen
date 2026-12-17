package org.oxygen.module.modules.render

import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.BooleanValue

@ModuleInfo(name = "TrueSight", category = Category.Render)
object TrueSight : Module() {

	var entities by setting(BooleanValue("Entities", false))
    var barriers by setting(BooleanValue("Barriers", false))
}