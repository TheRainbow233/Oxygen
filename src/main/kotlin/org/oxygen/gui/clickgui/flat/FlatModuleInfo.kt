package org.oxygen.gui.clickgui.flat

import org.oxygen.module.Module
import org.oxygen.utils.Lang

object FlatModuleInfo {

    fun describe(module: Module): String {
        val key = "clickgui.module.${module.name}.desc"
        val text = Lang.tr(key)
        return if (text == key) Lang.tr("clickgui.module.fallback", module.category.type) else text
    }
}
