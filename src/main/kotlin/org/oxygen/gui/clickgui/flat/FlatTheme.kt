package org.oxygen.gui.clickgui.flat

import org.oxygen.gui.clickgui.brisk.ClickGuiTheme
import org.oxygen.module.Category

data class FlatPalette(
    val accent: Int,
    val accentDeep: Int,
    val accentSoft: Int,
    val accentSofter: Int,
    val window: Int,
    val sidebar: Int,
    val surface2: Int,
    val card: Int,
    val cardBorder: Int,
    val divider: Int,
    val windowBorder: Int,
    val ink: Int,
    val ink2: Int,
    val muted: Int,
    val muted2: Int,
    val track: Int,
    val switchOff: Int,
    val scroll: Int,
    val floatBg: Int,
    val blockTile: Int,
    val selectedBorder: Int,
    val windowShadowRgb: Int,
    val cardShadowRgb: Int,
    val accentShadowRgb: Int,
    val veilTop: Int,
    val veilBottom: Int,
    val dim: Int,
    val windowShadowStrength: Float
)

object FlatTheme {

    const val WHITE = 0xFFFFFFFF.toInt()
    const val TRANSPARENT = 0x00000000

    val LIGHT = FlatPalette(
        accent = 0xFF6B8AF6.toInt(),
        accentDeep = 0xFF4F6FE8.toInt(),
        accentSoft = 0xFFE7EEFF.toInt(),
        accentSofter = 0xFFF1F5FF.toInt(),
        window = 0xEDF8FBFF.toInt(),
        sidebar = 0xB8E7EFFD.toInt(),
        surface2 = 0xFFEDF3FF.toInt(),
        card = 0xB8FFFFFF.toInt(),
        cardBorder = 0x246C8AF7,
        divider = 0x216C8AF7,
        windowBorder = 0xDBFFFFFF.toInt(),
        ink = 0xFF34425F.toInt(),
        ink2 = 0xFF4C5E86.toInt(),
        muted = 0xFF7B89A8.toInt(),
        muted2 = 0xFF97A4BE.toInt(),
        track = 0xFFDCE5F7.toInt(),
        switchOff = 0xFFCDD8EC.toInt(),
        scroll = 0xFFC3CFF0.toInt(),
        floatBg = 0xFFF7F9FF.toInt(),
        blockTile = 0xFFDFE7F6.toInt(),
        selectedBorder = 0x3D6C8AF7,
        windowShadowRgb = 0x122246,
        cardShadowRgb = 0x2C447A,
        accentShadowRgb = 0x6B8AF6,
        veilTop = withAlphaInt(0x0F192C, 0x6B),
        veilBottom = withAlphaInt(0x0C1526, 0x85),
        dim = 0x590A1220,
        windowShadowStrength = 0.30f
    )

    val DARK = FlatPalette(
        accent = 0xFF7B98FF.toInt(),
        accentDeep = 0xFFA9BDFF.toInt(),
        accentSoft = 0x2B7B98FF,
        accentSofter = 0x177B98FF,
        window = 0xED141B2A.toInt(),
        sidebar = 0xB81F283C.toInt(),
        surface2 = 0x0FFFFFFF,
        card = 0x0BFFFFFF,
        cardBorder = 0x13FFFFFF,
        divider = 0x13FFFFFF,
        windowBorder = 0x17FFFFFF,
        ink = 0xFFE9EEFC.toInt(),
        ink2 = 0xFFC6D0E8.toInt(),
        muted = 0xFF8B9AB8.toInt(),
        muted2 = 0xFF71809E.toInt(),
        track = 0x1AFFFFFF,
        switchOff = 0x29FFFFFF,
        scroll = 0x33FFFFFF,
        floatBg = 0xFF222A3C.toInt(),
        blockTile = 0x33FFFFFF,
        selectedBorder = 0x4D7B98FF,
        windowShadowRgb = 0x000000,
        cardShadowRgb = 0x000000,
        accentShadowRgb = 0x7B98FF,
        veilTop = withAlphaInt(0x0A101C, 0x94),
        veilBottom = withAlphaInt(0x080D18, 0xAD),
        dim = 0x66050812,
        windowShadowStrength = 0.40f
    )

    val current: FlatPalette
        get() = if (ClickGuiTheme.isLight) LIGHT else DARK
}

object FlatMetrics {
    const val STAGE_W = 1920f
    const val STAGE_H = 1080f

    const val WIN_W = 1280f
    const val WIN_H = 760f
    const val WIN_X = (STAGE_W - WIN_W) / 2f
    const val WIN_Y = (STAGE_H - WIN_H) / 2f
    const val WIN_R = 30f

    const val SIDEBAR_W = 230f
    const val MODULES_W = 322f
    const val SETTINGS_X = WIN_X + SIDEBAR_W + MODULES_W

    const val CAT_X = WIN_X + 18f
    const val CAT_W = 194f
    const val CAT_H = 46f
    const val CAT_GAP = 6f
    const val CAT_TOP = WIN_Y + 123f

    const val SEARCH_X = WIN_X + SIDEBAR_W + 20f
    const val SEARCH_Y = WIN_Y + 24f
    const val SEARCH_W = 284f
    const val SEARCH_H = 46f
    const val MOD_LIST_X = WIN_X + SIDEBAR_W + 20f
    const val MOD_ROW_W = 284f
    const val MOD_ROW_H = 46f
    const val MOD_ROW_GAP = 6f
    const val MOD_LIST_TOP = WIN_Y + 123f
    const val MOD_LIST_BOTTOM = WIN_Y + WIN_H - 20f

    const val SET_CONTENT_X = SETTINGS_X + 32f
    const val SET_CONTENT_W = 668f
    const val SET_CONTENT_RIGHT = SET_CONTENT_X + SET_CONTENT_W
    const val SET_HEADER_CY = WIN_Y + 45f
    const val SET_DIVIDER_Y = WIN_Y + 107f
    const val SET_LIST_TOP = WIN_Y + 124f
    const val SET_LIST_BOTTOM = WIN_Y + WIN_H - 22f

    const val CARD_PAD_X = 16f
    const val CARD_GAP = 12f

    const val CS_BUTTON_X = WIN_X + 18f
    const val CS_BUTTON_W = 194f
    const val CS_BUTTON_H = 52f
    const val CS_BUTTON_Y = WIN_Y + WIN_H - 64f - CS_BUTTON_H

    const val CS_X = WIN_X + SIDEBAR_W
    const val CS_Y = WIN_Y
    const val CS_W = WIN_W - SIDEBAR_W
    const val CS_H = WIN_H
    const val CS_PAD_L = 30f
    const val CS_PAD_R = 28f
    const val CS_TITLE_Y = WIN_Y + 43f
    const val CS_SUB_Y = WIN_Y + 70f
    const val CS_DIVIDER_Y = WIN_Y + 88f
    const val CS_BODY_TOP = WIN_Y + 106f
    const val CS_BODY_BOTTOM = WIN_Y + WIN_H - 22f
    const val CS_LIST_X = CS_X + CS_PAD_L
    const val CS_LIST_W = 268f
    const val CS_LIST_DIVIDER_X = CS_LIST_X + CS_LIST_W + 18f
    const val CS_DETAIL_X = CS_LIST_DIVIDER_X + 30f
    const val CS_DETAIL_W = CS_X + CS_W - CS_PAD_R - CS_DETAIL_X
}

object FlatIcons {
    const val SEARCH = "\ue8b6"
    const val EXPAND = "\ue5cf"
    const val ADD = "\ue145"
    const val REMOVE = "\ue15b"
    const val CHECK = "\ue5ca"

    const val COMBAT = "\uf889"
    const val MOVEMENT = "\ue566"
    const val RENDER = "\ue40a"
    const val PLAYER = "\uf0d3"
    const val WORLD = "\ue80b"
    const val CLIENT = "\ue429"

    fun of(category: Category): String = when (category) {
        Category.Combat -> COMBAT
        Category.Movement -> MOVEMENT
        Category.Render -> RENDER
        Category.Player -> PLAYER
        Category.World -> WORLD
        Category.ClientSetting -> CLIENT
    }
}

data class FlatRect(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
    val cx: Float get() = x + w / 2f
    val cy: Float get() = y + h / 2f

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= right && py >= y && py <= bottom

    fun contains(px: Float, py: Float, pad: Float): Boolean =
        px >= x - pad && px <= right + pad && py >= y - pad && py <= bottom + pad
}

fun FlatUi.drawSwitchWidget(
    x: Float, y: Float, width: Float, height: Float,
    progress: Float, pal: FlatPalette, alphaFactor: Float = 1f
) {
    val p = progress.coerceIn(0f, 1f)
    val trackColor = lerpColor(pal.switchOff, pal.accent, p)
    val track = if (alphaFactor < 0.999f) scaleAlpha(trackColor, alphaFactor) else trackColor
    drawRoundedRect(x, y, width, height, height / 2f, track)

    val inset = if (height >= 22f) 3f else 2f
    val knob = height - inset * 2f
    val knobX = x + inset + (width - inset * 2f - knob) * p + knob / 2f
    val knobY = y + height / 2f
    drawCircle(knobX, knobY + 0.8f, knob / 2f + 0.7f, scaleAlpha(0x182A52, 0.20f * alphaFactor))
    drawCircle(knobX, knobY, knob / 2f, scaleAlpha(FlatTheme.WHITE, alphaFactor))
}

fun hexColor(rgb: Int): String = String.format(java.util.Locale.ROOT, "#%06X", rgb and 0xFFFFFF)
