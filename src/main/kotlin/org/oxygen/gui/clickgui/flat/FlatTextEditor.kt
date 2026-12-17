package org.oxygen.gui.clickgui.flat

internal interface FlatTextEditor {
    fun containsVirtual(mx: Float, my: Float): Boolean

    fun onKeyTyped(typedChar: Char, keyCode: Int): Boolean

    fun onFocusLost()
}
