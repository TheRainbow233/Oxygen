package org.oxygen.gui.clickgui.brisk.elements.mod

import org.oxygen.gui.clickgui.brisk.ClickUI
import org.oxygen.module.setting.Setting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import org.lwjgl.input.Mouse

abstract class UISettings(val parent: ClickUI, var type: Setting<*>?) {
    abstract fun draw(x: Int, y: Float, mouseX: Int): Float

    abstract fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int): Boolean

    abstract fun mouseReleased(mouseX: Int, mouseY: Int, state: Int)

    fun isVisible(): Boolean {
        return type?.isVisible() ?: true
    }

    companion object {
        var allHeight: Float = 0f
        var startY: Float = 0f

        fun handleMouseInput(x: Int, y: Int, height: Int) {
            val sr = ScaledResolution(Minecraft.getMinecraft())
            val mouseX = Mouse.getEventX() * sr.getScaledWidth() / Minecraft.getMinecraft().displayWidth
            val mouseY =
                sr.getScaledHeight() - Mouse.getEventY() * sr.getScaledHeight() / Minecraft.getMinecraft().displayHeight - 1
            if (Mouse.getEventDWheel() != 0) {
                if (isHovered(mouseX, mouseY, x, y, height)) {
                    val height2 = y + height
                    startY += (Mouse.getEventDWheel() / 15).toFloat()
                    if (startY < -allHeight + height2) {
                        startY = -allHeight + height2
                    }
                    if (startY > 0) {
                        startY = 0f
                    }
                }
            }
        }

        private fun isHovered(mouseX: Int, mouseY: Int, x: Int, y: Int, heightIn: Int): Boolean {
            val x2 = x + 203
            val y2 = y
            val width = 195
            val height = heightIn
            return mouseX >= x2 && mouseX <= (x2 + width) && mouseY >= y2 && mouseY <= (y2 + height)
        }
    }
}
