package org.oxygen.gui.clickgui.brisk.elements.mod

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.brisk.ClickGuiTheme
import org.oxygen.gui.clickgui.brisk.ClickUI
import org.oxygen.module.Module
import org.oxygen.utils.Message
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

class UIMods(private val parent: ClickUI, var mod: Module) {
    var y: Float = 0f
    var x: Int = 0

    fun draw() {
        val font = Oxygen.fontmanager.font(18)

        if (this.mod.toggle) {
            RenderUtil.drawRoundedRect(
                (this.parent.x + 102).toFloat(),
                (this.y - 2),
                (this.parent.x + 200).toFloat(),
                (this.y + 16),3.0f,
                ClickGuiTheme.moduleHighlight
            )
        }

        font.drawString(
            if (setKeyMod === this.mod && listening) "Listening..." else this.mod.name,
            this.x.toFloat(),
            this.y.toInt().toFloat(),
            if (this.mod.toggle) ClickGuiTheme.moduleName else ClickGuiTheme.moduleNameDisabled
        )
        if (this.mod.settings.isNotEmpty()) {
            font.drawString(
                if (extended === mod) "-" else "+",
                (if (extended === mod) x + 81 else x + 80).toFloat(),
                (y).toInt().toFloat(),
                ClickGuiTheme.moduleExpandMark
            )
        }
    }

    fun handleMouseInput() {
        val sr = ScaledResolution(Minecraft.getMinecraft())
        val mouseX = Mouse.getEventX() * sr.scaledWidth / Minecraft.getMinecraft().displayWidth
        val mouseY =
            sr.scaledHeight - Mouse.getEventY() * sr.scaledHeight / Minecraft.getMinecraft().displayHeight - 1
        if (Mouse.getEventDWheel() != 0) {
            val height = this.parent.y + this.parent.heightIn
            if (this.isHovered(mouseX, mouseY)) {
                startY += (Mouse.getEventDWheel() / 15).toFloat()
                if (startY < -allHeight + height) {
                    startY = -allHeight + height
                }
                if (startY > 0) {
                    startY = 0f
                }
            }
        }
    }

    fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        val x = this.parent.x + 102
        val y = this.y - 2
        val width = 100
        val height = 16
        if (mouseX >= x && mouseX <= (x + width) && mouseY >= y && mouseY <= (y + height)) {
            when (mouseButton) {
                0 -> this.mod.toggle = !this.mod.toggle
                1 -> {
                    extended = if (this.mod.settings.isNotEmpty()) this.mod else null
                    currentMod = this.mod
                    UISettings.startY = 0f
                }
                2 -> {
                    setKeyMod = this.mod
                    listening = true
                }
            }
        }
    }

    fun isHovered(mouseX: Int, mouseY: Int): Boolean {
        val x = this.parent.x + 100
        val y = this.parent.y
        val width = 100
        val height = this.parent.heightIn
        return mouseX >= x && mouseX <= (x + width) && mouseY >= y && mouseY <= (y + height)
    }

    companion object {
        private var setKeyMod: Module? = null
        var extended: Module? = null
        var currentMod: Module? = null
        private var listening = false
        var allHeight: Float = 0f
        var startY: Float = 0f

        fun keyTyped(typedChar: Char, keyCode: Int): Boolean {
            val target = setKeyMod
            if (!listening || target == null) {
                return false
            }
            if (keyCode != Keyboard.KEY_ESCAPE) {
                target.keyCode = keyCode
                Message.tellPlayer("Bind", target.name + " has been bound to " + Keyboard.getKeyName(keyCode))
            } else {
                target.keyCode = Keyboard.KEY_NONE
                Message.tellPlayer("Bind", "Unbound " + target.name)
            }
            listening = false
            return true
        }
    }
}
