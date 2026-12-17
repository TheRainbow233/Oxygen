package org.oxygen.utils.keystrokes

import org.oxygen.module.modules.render.KeyStrokes
import net.minecraft.client.gui.Gui

abstract class KeyStrokeButton(
    protected val xOffset: Int,
    protected val yOffset: Int
) {

    protected abstract val name: String

    protected abstract val pressed: Boolean

    protected open val width: Int get() = 22
    protected open val height: Int get() = 22

    val offsetX: Int get() = xOffset
    val offsetY: Int get() = yOffset
    val boxWidth: Int get() = width
    val boxHeight: Int get() = height

    private var wasPressed: Boolean? = null
    private var lastPress = 0L

    private var background = 0

    private var textBrightness = 1.0

    protected fun updateAnimation() {
        val down = pressed
        val now = System.currentTimeMillis()
        val previous = wasPressed

        if (previous == null) {
            wasPressed = down
            lastPress = now - SETTLE_MS
        } else if (previous != down) {
            wasPressed = down
            lastPress = now
        }

        val elapsed = (now - lastPress).coerceAtLeast(0L)
        if (down) {
            background = minOf(255, (COLOR_PER_MS * elapsed).toInt())
            textBrightness = (1.0 - elapsed / TEXT_FADE_MS).coerceAtLeast(0.0)
        } else {
            background = (255 - COLOR_PER_MS * elapsed).coerceAtLeast(0L).toInt()
            textBrightness = (elapsed / TEXT_FADE_MS).coerceAtMost(1.0)
        }
    }

    protected fun drawBox(x: Int, y: Int, rainbow: Int) {
        val left = x + xOffset
        val top = y + yOffset
        if (KeyStrokes.backgroundRainbow) {
            Gui.drawRect(left, top, left + width, top + height, rainbow)
        }
        val level = background
        Gui.drawRect(
            left, top, left + width, top + height,
            BG_ALPHA or (level shl 16) or (level shl 8) or level
        )
    }

    protected fun drawOutline(x: Int, y: Int, rainbow: Int) {
        if (!KeyStrokes.rect) {
            return
        }
        val color = if (KeyStrokes.rectRainbow) rainbow else OPAQUE_WHITE
        val left = x + xOffset
        val top = y + yOffset
        Gui.drawRect(left, top, left + width, top + 1, color)
        Gui.drawRect(left, top, left + 1, top + height, color)
        Gui.drawRect(left, top + height - 1, left + width, top + height, color)
        Gui.drawRect(left + width - 1, top, left + width, top + height, color)
    }

    protected fun dimText(color: Int): Int {
        val brightness = textBrightness
        val red = ((color shr 16 and 0xFF) * brightness).toInt()
        val green = ((color shr 8 and 0xFF) * brightness).toInt()
        val blue = ((color and 0xFF) * brightness).toInt()
        return OPAQUE_ALPHA or (red shl 16) or (green shl 8) or blue
    }

    private companion object {
        const val COLOR_PER_MS = 2L

        const val TEXT_FADE_MS = 20.0

        const val SETTLE_MS = 300L

        const val BG_ALPHA = 0x78000000

        const val OPAQUE_WHITE = 0xFFFFFF

        const val OPAQUE_ALPHA = -0x1000000
    }
}
