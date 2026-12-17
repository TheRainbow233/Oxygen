package org.oxygen.utils.keystrokes

import org.oxygen.Oxygen
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.settings.KeyBinding
import org.lwjgl.input.Keyboard

class Key(
    private val key: KeyBinding,
    xOffset: Int,
    yOffset: Int
) : KeyStrokeButton(xOffset, yOffset) {

    private var cachedName = ""

    override val name: String
        get() = cachedName

    override val pressed: Boolean
        get() = key.isKeyDown

    private val isSpace: Boolean
        get() = Keyboard.getKeyName(key.keyCode) == SPACE_NAME

    override val width: Int
        get() = if (isSpace) SPACE_WIDTH else 22

    override val height: Int
        get() = if (isSpace) SPACE_HEIGHT else 22

    fun render(x: Int, y: Int, textColor: Int, rainbow: Int) {
        cachedName = Keyboard.getKeyName(key.keyCode)
        updateAnimation()
        drawBox(x, y, rainbow)
        drawOutline(x, y, rainbow)

        val label = cachedName
        val left = x + xOffset
        val top = y + yOffset

        if (label == SPACE_NAME) {
            RenderUtil.drawHLine(
                (left + SPACE_LINE_INSET).toDouble(),
                (top + 5).toDouble(),
                (left + SPACE_WIDTH - SPACE_LINE_INSET).toDouble(),
                (top + 5).toDouble(),
                1f,
                dimText(textColor)
            )
            return
        }

        val font = Oxygen.fontmanager.font(18)
        val textWidth = font.getStringWidth(label)
        font.drawString(
            label,
            left + 12f - textWidth / 2f,
            (top + 5).toFloat(),
            dimText(textColor)
        )
    }

    private companion object {
        const val SPACE_NAME = "SPACE"
        const val SPACE_WIDTH = 70
        const val SPACE_HEIGHT = 11

        const val SPACE_LINE_INSET = 18
    }
}
