package org.oxygen.gui.clickgui.brisk

import org.oxygen.module.modules.client.ClickGui
import org.oxygen.utils.render.ColorUtils
import java.awt.Color

object ClickGuiTheme {

    const val DARK: String = "Dark"
    const val LIGHT: String = "Light"

    val isLight: Boolean
        get() = ClickGui.mode == LIGHT

    private fun colorOf(dark: Int, light: Int): Int = if (isLight) light else dark

    val windowBackground: Int
        get() = colorOf(Color(27, 27, 27).rgb, ColorUtils.WHITE.color)

    val title: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.AZURE.color)

    val version: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.GREY.color)

    val watermark: Int
        get() = ColorUtils.GREY.color

    val shadowStrong: Int
        get() = Color(0, 0, 0, 180).rgb

    val shadowSoft: Int
        get() = Color(0, 0, 0, 20).rgb

    val categoryHighlight: Int
        get() = colorOf(ColorUtils.GREY.color, ColorUtils.AZURE.color)

    val categoryText: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.BLACK.color)

    val moduleHighlight: Int
        get() = colorOf(ColorUtils.GREY.color, ColorUtils.AZURE.color)

    val moduleName: Int
        get() = ColorUtils.WHITE.color

    val moduleNameDisabled: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.AZURE.color)

    val moduleExpandMark: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.GREY.color)

    val panelTitle: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.BLACK.color)

    val panelHint: Int
        get() = colorOf(Color(167, 167, 167).rgb, ColorUtils.BLACK.color)

    val settingLabel: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.BLACK.color)

    val switchBorder: Int
        get() = ColorUtils.SILVER.color

    val indicatorOn: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.AZURE.color)

    val indicatorOff: Int
        get() = colorOf(ColorUtils.GREY.color, ColorUtils.AQUA.color)

    val sliderTrack: Int
        get() = colorOf(ColorUtils.DARKGREY.color, ColorUtils.GREY.color)

    val sliderFilled: Int
        get() = colorOf(ColorUtils.GREY.color, ColorUtils.AZURE.color)

    val sliderKnob: Int
        get() = colorOf(ColorUtils.WHITE.color, ColorUtils.AZURE.color)
}
