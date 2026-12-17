package org.oxygen.gui.clickgui.flat

import org.oxygen.module.setting.Setting

internal abstract class FlatSettingCard(protected val screen: FlatClickGui, val setting: Setting<*>) {

    protected val ui get() = screen.ui
    protected val pal get() = screen.palette

    var x: Float = 0f
        private set
    var y: Float = 0f
        private set
    var width: Float = 0f
        private set

    val visible: Boolean get() = setting.isVisible()

    fun setBounds(nx: Float, ny: Float, nw: Float) {
        x = nx
        y = ny
        width = nw
    }

    abstract fun height(): Float

    abstract fun draw(mx: Float, my: Float)

    open fun updateDrag(mx: Float, my: Float) {}

    open fun mouseClicked(mx: Float, my: Float, button: Int): Boolean = false

    open fun mouseReleased(button: Int) {}

    open val hasOverlay: Boolean get() = false

    open fun drawOverlay(mx: Float, my: Float) {}

    open fun mouseClickedOverlay(mx: Float, my: Float, button: Int): Boolean = false

    open fun mouseScrolledOverlay(mx: Float, my: Float, amount: Float): Boolean = false

    open fun closeOverlay() {}

    fun isHovered(mx: Float, my: Float): Boolean =
        mx >= x && mx <= x + width && my >= y && my <= y + height()

    protected fun drawCard() {
        val h = height()
        ui.drawSoftShadow(x, y, width, h, 16f, pal.cardShadowRgb, 0.06f, 3f, 2f, 2)
        ui.drawRoundedRect(x, y, width, h, 16f, pal.card)
        ui.drawRoundedOutline(x, y, width, h, 16f, pal.cardBorder, 1f)
    }

    protected fun drawChip(x: Float, y: Float, w: Float, h: Float, radius: Float, hover: Float) {
        ui.drawRoundedRect(x, y, w, h, radius, pal.surface2)
        val border = if (hover > 0.01f) lerpColor(pal.cardBorder, pal.accent, hover * 0.7f) else pal.cardBorder
        ui.drawRoundedOutline(x, y, w, h, radius, border, if (hover > 0.5f) 1.2f else 1f)
    }
}
