package org.oxygen.gui.clickgui.flat

internal interface FlatPopup {
    fun draw(mx: Float, my: Float)

    fun mouseClicked(mx: Float, my: Float, button: Int): Boolean

    fun mouseReleased(button: Int) {}

    fun mouseScrolled(mx: Float, my: Float, amount: Float): Boolean = false

    fun keyTyped(typedChar: Char, keyCode: Int): Boolean = false
}
