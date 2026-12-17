package org.oxygen.utils.keystrokes

import org.oxygen.Oxygen
import org.oxygen.module.modules.render.KeyStrokes
import org.lwjgl.input.Mouse

class MouseButton(
    private val button: Int,
    xOffset: Int,
    yOffset: Int
) : KeyStrokeButton(xOffset, yOffset) {

    private val clicks = ArrayList<Long>(16)

    override val name: String
        get() = BUTTON_NAMES.getOrElse(button) { "M$button" }

    override val pressed: Boolean
        get() = button in BUTTON_NAMES.indices && Mouse.isButtonDown(button)

    override val width: Int get() = 34
    override val height: Int get() = 22

    fun addClick() {
        val now = System.currentTimeMillis()
        clicks.add(now)
        prune(now)
    }

    fun render(x: Int, y: Int, textColor: Int, rainbow: Int) {
        updateAnimation()
        drawBox(x, y, rainbow)
        drawOutline(x, y, rainbow)

        val left = x + xOffset
        val top = y + yOffset
        val cps = currentCps()

        if (KeyStrokes.mode.equals("Low", true)) {
            val font = Oxygen.fontmanager.font(18)
            val label = name
            font.drawString(
                label,
                left + 18f - font.getStringWidth(label) / 2f,
                (top + 3).toFloat(),
                dimText(textColor)
            )

            val small = Oxygen.fontmanager.font(12)
            val cpsText = "$cps CPS"
            small.drawString(
                cpsText,
                left + 17f - small.getStringWidth(cpsText) / 2f,
                (top + 12).toFloat(),
                dimText(0xFFFFFF)
            )
            return
        }

        val font = Oxygen.fontmanager.font(18)
        val text = if (cps == 0) name else "$cps CPS"
        font.drawString(
            text,
            left + (if (cps == 0) 18f else 17f) - font.getStringWidth(text) / 2f,
            (top + if (cps == 0) 5 else 6).toFloat(),
            dimText(textColor)
        )
    }

    private fun currentCps(): Int {
        prune(System.currentTimeMillis())
        return clicks.size
    }

    private fun prune(now: Long) {
        clicks.removeAll { now - it >= CPS_WINDOW_MS }
    }

    private companion object {
        val BUTTON_NAMES = arrayOf("LMB", "RMB")

        const val CPS_WINDOW_MS = 1000L
    }
}
