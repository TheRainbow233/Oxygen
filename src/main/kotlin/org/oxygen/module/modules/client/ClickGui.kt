package org.oxygen.module.modules.client

import org.oxygen.gui.clickgui.brisk.ClickUI
import org.oxygen.gui.clickgui.flat.FlatClickGui
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.ModeValue
import org.lwjgl.input.Keyboard

@ModuleInfo(name = "ClickGui", category = Category.ClientSetting, keyCode = Keyboard.KEY_RSHIFT)
object ClickGui: Module() {

    val mode by setting(ModeValue("Color", "Light", arrayOf("Light", "Dark")))

    var briskGUI = ClickUI()

    var flatGUI = FlatClickGui()

    override fun onEnable() {
        if (!Module.applyingConfig && mc.currentScreen !== flatGUI) {
            mc.displayGuiScreen(flatGUI)
        }
        this.toggle = false
    }

    override fun onDisable() {}
}
