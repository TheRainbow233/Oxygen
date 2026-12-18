package org.oxygen.module.modules.render

import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue

@ModuleInfo(name = "BetterChat", category = Category.Render, toggle = true)
class BetterChat : Module() {

    val chatFont by setting(BooleanValue("ChatFont", true))
    val chatCombine by setting(BooleanValue("ChatCombine", true))
    val chatAnim by setting(BooleanValue("ChatAnimation", true))
    val chatRect by setting(BooleanValue("ChatRect", true))
}
