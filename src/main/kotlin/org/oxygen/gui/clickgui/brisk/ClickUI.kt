package org.oxygen.gui.clickgui.brisk

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.file.files.ClientConfig
import org.oxygen.file.files.ModuleConfig
import org.oxygen.gui.clickgui.brisk.elements.mod.UIMods
import org.oxygen.utils.Lang
import org.oxygen.utils.Message
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11
import java.io.IOException
import java.util.*

class ClickUI : GuiScreen() {
    var manager: UIManager? = null
    var widthIn: Int = 0
    var heightIn: Int = 0
    private var dragging = false
    var x: Int = 0
    var y: Int = 0
    private var x2 = 0
    private var y2 = 0

    override fun initGui() {
        this.manager = UIManager(this)
        val sr = ScaledResolution(this.mc)
        val width = sr.scaledWidth / 2
        val height = sr.scaledHeight / 2
        this.x = width - 200
        this.y = height - 120
        this.widthIn = 400
        this.heightIn = 240
        try {
            if (MinecraftWrapper.isInWorld) {
                this.mc.entityRenderer.loadShader(ResourceLocation("shaders/post/blur.json"))
            }
        } catch (e: Throwable) {
            Message.tellPlayer("[Oxygen]", Lang.tr("clickgui.blur_error"))
        }
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        if (this.dragging) {
            this.x = this.x2 + mouseX
            this.y = this.y2 + mouseY
        }
        this.cutScreen(
            this.x.toFloat(),
            this.y.toFloat(),
            (this.x + this.widthIn).toFloat(),
            (this.y + this.heightIn).toFloat()
        )
        RenderUtil.drawRoundedRect(
            this.x.toFloat(),
            this.y.toFloat(),
            (this.x + this.widthIn).toFloat(),
            (this.y + this.heightIn).toFloat(),
            3f,
            ClickGuiTheme.windowBackground
        )
        RenderUtil.drawGradientSideways(
            (this.x + 100).toDouble(),
            this.y.toDouble(),
            (this.x + 102).toDouble(),
            (this.y + this.heightIn).toDouble(),
            ClickGuiTheme.shadowStrong,
            ClickGuiTheme.shadowSoft
        )
        RenderUtil.drawGradientSideways(
            (this.x + 200).toDouble(),
            this.y.toDouble(),
            (this.x + 202).toDouble(),
            (this.y + this.heightIn).toDouble(),
            ClickGuiTheme.shadowSoft,
            ClickGuiTheme.shadowStrong
        )
        Oxygen.fontmanager.font(30).drawString(
            Oxygen.NAME.uppercase(Locale.getDefault()),
            (this.x + 19).toFloat(),
            this.y.toFloat(),
            ClickGuiTheme.title
        )
        Oxygen.fontmanager.font(12).drawString(
            Oxygen.VERSION,
            (this.x + 34).toFloat(),
            (this.y + 17).toFloat(),
            ClickGuiTheme.version
        )
        Oxygen.fontmanager.font(15)
            .drawString("UI Made By Pipi", (this.x + 5).toFloat(), (this.y + 230).toFloat(), ClickGuiTheme.watermark)
        this.manager?.drawScreen(mouseX, mouseY, partialTicks)
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        super.drawScreen(mouseX, mouseY, partialTicks)
    }

    @Throws(IOException::class)
    override fun handleMouseInput() {
        this.manager?.handleMouseInput()
        super.handleMouseInput()
    }

    @Throws(IOException::class)
    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton == 0 && this.isHovered(mouseX, mouseY)) {
            this.x2 = this.x - mouseX
            this.y2 = this.y - mouseY
            this.dragging = true
        }
        this.manager?.mouseClicked(mouseX, mouseY, mouseButton)
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        if (state == 0) {
            this.dragging = false
        }
        this.manager?.mouseReleased(mouseX, mouseY, state)
        super.mouseReleased(mouseX, mouseY, state)
    }

    @Throws(IOException::class)
    override fun keyTyped(typedChar: Char, keyCode: Int) {
        this.manager?.keyTyped(typedChar, keyCode)
        if (!UIMods.keyTyped(typedChar, keyCode)) {
            super.keyTyped(typedChar, keyCode)
        }
    }

    override fun onGuiClosed() {
        try {
            this.mc.entityRenderer.stopUseShader()
        } catch (e: Throwable) {
            Message.tellPlayer("[Oxygen]", Lang.tr("clickgui.blur_error"))
        }
        Oxygen.filemanager.save<ModuleConfig>()
        Oxygen.filemanager.save<ClientConfig>()
    }

    private fun cutScreen(left: Float, top: Float, right: Float, bottom: Float) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
        RenderUtil.doGlScissor(left, top, right - left, bottom - top)
    }

    fun isHovered(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= this.x && mouseX <= (this.x + 100) && mouseY >= this.y && mouseY <= (this.y + 28)
    }
}
