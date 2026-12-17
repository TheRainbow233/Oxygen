package org.oxygen.module.modules.render

import org.oxygen.annotations.ModuleInfo
import org.oxygen.gui.hud.HudManager
import org.oxygen.gui.hud.ScoreboardHudElement
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ColorSetting
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.module.setting.TextSetting
import java.awt.Color

@ModuleInfo(name = "Scoreboard", category = Category.Render)
class Scoreboard : Module() {
    val scale by setting(NumberValue("Scale", 0.7, 0.5, 2.0, 0.05))
    val backgroundColor by setting(ColorSetting("BackgroundColor", Color(15, 15, 15, 145).rgb, true))
    val cornerRadius by setting(NumberValue("CornerRadius", 6.0, 0.0, 20.0, 0.5))
    val backgroundBlur by setting(BooleanValue("BackgroundBlur", true))
    val blurStrength by setting(
        NumberValue("BlurStrength", 15.0, 1.0, 30.0, 1.0, { backgroundBlur })
    )
    val dropShadow by setting(BooleanValue("DropShadow", true))
    val shadowBlur by setting(
        NumberValue("ShadowBlur", 8.0, 1.0, 30.0, 1.0, { dropShadow })
    )
    val shadowColor by setting(
        ColorSetting(
            "ShadowColor", Color(0, 0, 0, 80).rgb, true,
            { dropShadow }
        )
    )

    val replaceFrom by setting(TextSetting("ReplaceFrom", "", 128))
    val replaceTo by setting(TextSetting("ReplaceTo", "", 128))

    fun replaceText(text: String): String {
        val from = replaceFrom
        if (from.isEmpty()) return text
        return text.replace(from, replaceTo)
    }

    init {
        instance = this
        HudManager.register(ScoreboardHudElement(this))
    }

    companion object {
        @JvmField
        var instance: Scoreboard? = null

        @JvmStatic
        fun shouldReplaceVanilla(): Boolean = instance?.toggle == true
    }
}
