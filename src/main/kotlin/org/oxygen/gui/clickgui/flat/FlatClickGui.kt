package org.oxygen.gui.clickgui.flat

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.file.files.ClientConfig
import org.oxygen.file.files.ModuleConfig
import org.oxygen.gui.hud.HudEditorScreen
import org.oxygen.gui.mainmenu.MainMenu
import org.oxygen.module.Category
import org.oxygen.module.modules.client.Client
import org.oxygen.module.Module
import org.oxygen.utils.Message
import org.oxygen.utils.Lang
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.ResourceLocation
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import kotlin.math.max

class FlatClickGui : GuiScreen() {

    internal val ui = FlatUi()
    internal var palette: FlatPalette = FlatTheme.current
    internal var nowMs: Long = 0L
    internal var dt: Float = 0.016f
    private var lastFrameMs: Long = 0L

    internal var currentCategory: Category = Category.Combat
        private set
    internal var selectedModule: Module? = null
        private set

    internal var clientSettingOpen: Boolean = false
        private set

    internal val sidebar = FlatSidebar(this)
    internal val moduleList = FlatModuleList(this)
    internal val settingsPanel = FlatSettingsPanel(this)
    internal val clientSettingPage = FlatClientSettingPage(this)

    internal var popup: FlatPopup? = null
        private set
    internal var focusedEditor: FlatTextEditor? = null
        private set

    internal var mouseVX: Float = -1f
        private set
    internal var mouseVY: Float = -1f
        private set

    private var blurShaderActive = false

    private val modeSegments = arrayOf(FlatRect(0f, 0f, 0f, 0f), FlatRect(0f, 0f, 0f, 0f))
    private var hudTabHover = 0f

    override fun initGui() {
        super.initGui()
        val sr = ScaledResolution(mc)
        ui.update(sr)
        palette = FlatTheme.current

        sidebar.reset()
        moduleList.reset()
        settingsPanel.reset()
        clientSettingPage.reset()
        clientSettingOpen = false
        popup = null
        focusedEditor = null
        lastFrameMs = 0L

        if (savedCategory != null) {
            currentCategory = savedCategory!!
        }
        val remembered = savedModule
        if (remembered != null && remembered.category == currentCategory) {
            selectedModule = remembered
        }
        if (selectedModule == null || selectedModule!!.category != currentCategory) {
            selectedModule = defaultModuleFor(currentCategory)
        }
        savedCategory = currentCategory
        savedModule = selectedModule
        settingsPanel.onModuleChanged()
        settingsPanel.setClientSettingLayout(false)
        (Oxygen.moduleManager.getModule("Client") as? Client)?.refreshFontsAsync()

        if (MinecraftWrapper.isInWorld) {
            try {
                mc.entityRenderer.loadShader(ResourceLocation("shaders/post/blur.json"))
                blurShaderActive = true
            } catch (e: Throwable) {
                blurShaderActive = false
                if (!shaderErrorReported) {
                    shaderErrorReported = true
                    Message.tellPlayer("[Oxygen]", Lang.tr("clickgui.blur_error"))
                }
            }
        } else {
            blurShaderActive = false
        }
    }

    override fun onGuiClosed() {
        if (blurShaderActive) {
            try {
                mc.entityRenderer.stopUseShader()
            } catch (_: Throwable) {
            }
            blurShaderActive = false
        }
        focusText(null)
        moduleList.cancelBinding()
        popup = null
        savedCategory = currentCategory
        savedModule = selectedModule
        if (selectedModule?.category == Category.ClientSetting) {
            savedClientModule = selectedModule
        }
        Oxygen.filemanager.save<ModuleConfig>()
        Oxygen.filemanager.save<ClientConfig>()
        super.onGuiClosed()
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val sr = ScaledResolution(mc)
        ui.update(sr)
        palette = FlatTheme.current
        mouseVX = ui.toVirtualX(mouseX.toFloat())
        mouseVY = ui.toVirtualY(mouseY.toFloat())

        val now = System.currentTimeMillis()
        dt = if (lastFrameMs == 0L) 0.016f else ((now - lastFrameMs).coerceIn(0L, 50L) / 1000f)
        lastFrameMs = now
        nowMs = now

        if (!blurShaderActive) {
            RenderUtil.renderImage(MainMenu.Resource.getFlatBackground(), 0, 0, sr.scaledWidth, sr.scaledHeight)
        }

        GlStateManager.pushMatrix()
        GlStateManager.translate(ui.originX, ui.originY, 0f)
        GlStateManager.scale(ui.scale, ui.scale, 1f)
        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        try {
            drawWindow()
            sidebar.draw(mouseVX, mouseVY)
            if (clientSettingOpen) {
                clientSettingPage.draw(mouseVX, mouseVY)
            } else {
                moduleList.draw(mouseVX, mouseVY)
                settingsPanel.draw(mouseVX, mouseVY)
            }
            if (popup == null) {
                drawModeSwitch(mouseVX, mouseVY)
            }

            val activePopup = popup
            if (activePopup != null) {
                ui.drawRoundedRect(
                    FlatMetrics.WIN_X, FlatMetrics.WIN_Y,
                    FlatMetrics.WIN_W, FlatMetrics.WIN_H, FlatMetrics.WIN_R, palette.dim
                )
                activePopup.draw(mouseVX, mouseVY)
            }
        } finally {
            ui.clearScissor()
            GlStateManager.color(1f, 1f, 1f, 1f)
            GlStateManager.enableDepth()
            GlStateManager.popMatrix()
        }
    }

    private fun drawModeSwitch(mx: Float, my: Float) {
        val pal = palette
        val label1 = "ClickGui"
        val label2 = "HUD Editor"
        val tracking = 14f * 0.03f
        val segH = 36f
        val seg1W = max(118f, ui.textWidth(14, label1, tracking) + 36f)
        val seg2W = max(118f, ui.textWidth(14, label2, tracking) + 36f)
        val pillH = 44f
        val pillPad = 4f
        val pillW = seg1W + seg2W + pillPad * 2f
        val pillX = (FlatMetrics.STAGE_W - pillW) / 2f
        val pillY = (FlatMetrics.WIN_Y + FlatMetrics.WIN_H + FlatMetrics.STAGE_H) / 2f - pillH / 2f

        val seg1 = FlatRect(pillX + pillPad, pillY + pillPad, seg1W, segH)
        val seg2 = FlatRect(seg1.right, pillY + pillPad, seg2W, segH)
        modeSegments[0] = seg1
        modeSegments[1] = seg2

        ui.drawSoftShadow(pillX, pillY, pillW, pillH, pillH / 2f, pal.windowShadowRgb, 0.16f, 6f, 3f, 4)
        ui.drawRoundedRect(pillX, pillY, pillW, pillH, pillH / 2f, pal.window)
        ui.drawRoundedOutline(pillX, pillY, pillW, pillH, pillH / 2f, pal.windowBorder, 1f)
        ui.drawRoundedOutline(pillX + 1f, pillY + 1f, pillW - 2f, pillH - 2f, pillH / 2f - 1f, pal.cardBorder, 0.8f)

        ui.drawSoftShadow(seg1.x, seg1.y, seg1.w, seg1.h, segH / 2f, pal.accentShadowRgb, 0.22f, 4f, 3f, 4)
        ui.drawRoundedRect(seg1.x, seg1.y, seg1.w, seg1.h, segH / 2f, pal.accent)
        ui.drawTextCentered(14, label1, seg1.cx, seg1.cy, FlatTheme.WHITE, tracking)

        val hovered = seg2.contains(mx, my, 2f)
        hudTabHover = approach(hudTabHover, if (hovered) 1f else 0f, 16f)
        val e = hudTabHover
        if (e > 0.01f) {
            ui.drawRoundedRect(
                seg2.x, seg2.y, seg2.w, seg2.h, segH / 2f,
                withAlpha(pal.accentSoft, (alphaOf(pal.accentSoft) / 255f) * e)
            )
        }
        val textColor = lerpColor(pal.ink2, pal.accentDeep, e)
        ui.drawTextCentered(14, label2, seg2.cx, seg2.cy, textColor, tracking)
    }

    private fun mouseClickedModeSwitch(mx: Float, my: Float, button: Int): Boolean {
        if (button != 0) return false
        if (modeSegments[1].contains(mx, my, 2f)) {
            mc.displayGuiScreen(HudEditorScreen())
            return true
        }
        return modeSegments[0].contains(mx, my, 2f)
    }

    private fun drawWindow() {
        val x = FlatMetrics.WIN_X
        val y = FlatMetrics.WIN_Y
        val w = FlatMetrics.WIN_W
        val h = FlatMetrics.WIN_H
        val pal = palette
        ui.drawRoundedRect(x, y, w, h, FlatMetrics.WIN_R, pal.window)

        ui.enableScissor(x, y, FlatMetrics.SIDEBAR_W, h)
        ui.drawRoundedRect(x, y, w, h, FlatMetrics.WIN_R, pal.sidebar)
        ui.disableScissor()

        ui.drawRect(x + FlatMetrics.SIDEBAR_W, y, 1f, h, pal.divider)
        if (!clientSettingOpen) {
            ui.drawRect(x + FlatMetrics.SIDEBAR_W + FlatMetrics.MODULES_W, y, 1f, h, pal.divider)
        }

        ui.drawRoundedOutline(x, y, w, h, FlatMetrics.WIN_R, pal.windowBorder, 1f)
        ui.drawRoundedOutline(x + 1f, y + 1f, w - 2f, h - 2f, FlatMetrics.WIN_R - 1f, pal.cardBorder, 0.8f)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        val mx = ui.toVirtualX(mouseX.toFloat())
        val my = ui.toVirtualY(mouseY.toFloat())
        mouseVX = mx
        mouseVY = my

        val activePopup = popup
        if (activePopup != null) {
            focusText(null)
            activePopup.mouseClicked(mx, my, mouseButton)
            return
        }
        if (mouseClickedModeSwitch(mx, my, mouseButton)) {
            return
        }

        val editor = focusedEditor
        val keepFocus = editor != null && editor.containsVirtual(mx, my)
        if (!keepFocus) {
            focusText(null)
        }

        if (sidebar.mouseClicked(mx, my, mouseButton)) return
        if (clientSettingOpen) {
            clientSettingPage.mouseClicked(mx, my, mouseButton)
            return
        }
        if (moduleList.mouseClicked(mx, my, mouseButton)) return
        settingsPanel.mouseClicked(mx, my, mouseButton)
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        val activePopup = popup
        if (activePopup != null) {
            activePopup.mouseReleased(state)
            return
        }
        if (clientSettingOpen) {
            clientSettingPage.mouseReleased(state)
            return
        }
        moduleList.mouseReleased(state)
        settingsPanel.mouseReleased(state)
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel == 0) return
        val amount = wheel / 120f
        val activePopup = popup
        if (activePopup != null) {
            activePopup.mouseScrolled(mouseVX, mouseVY, amount)
            return
        }
        if (clientSettingOpen) {
            clientSettingPage.mouseScrolled(mouseVX, mouseVY, amount)
            return
        }
        if (moduleList.mouseScrolled(mouseVX, mouseVY, amount)) return
        settingsPanel.mouseScrolled(mouseVX, mouseVY, amount)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        val activePopup = popup
        if (activePopup != null) {
            activePopup.keyTyped(typedChar, keyCode)
            return
        }

        if (clientSettingOpen) {
            if (clientSettingPage.keyTyped(typedChar, keyCode)) return
            val clientEditor = focusedEditor
            if (clientEditor != null && clientEditor.onKeyTyped(typedChar, keyCode)) return
            if (keyCode == Keyboard.KEY_ESCAPE) {
                mc.displayGuiScreen(null)
                return
            }
            super.keyTyped(typedChar, keyCode)
            return
        }

        if (moduleList.keyTyped(keyCode)) return

        val editor = focusedEditor
        if (editor != null) {
            if (editor.onKeyTyped(typedChar, keyCode)) return
        }

        val ctrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL)
        if (ctrl && keyCode == Keyboard.KEY_F) {
            moduleList.focusSearch()
            return
        }

        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (editor != null) {
                focusText(null)
                return
            }
            mc.displayGuiScreen(null)
            return
        }
        super.keyTyped(typedChar, keyCode)
    }

    internal fun switchCategory(category: Category) {
        if (category == Category.ClientSetting) return
        if (!clientSettingOpen && currentCategory == category) return
        clientSettingOpen = false
        currentCategory = category
        savedCategory = category
        focusText(null)
        settingsPanel.closeOverlayCard()
        moduleList.onCategoryChanged()
        val target = defaultModuleFor(category)
        selectedModule = target
        savedModule = target
        settingsPanel.onModuleChanged()
        settingsPanel.setClientSettingLayout(false)
    }

    internal fun toggleClientSetting() {
        clientSettingOpen = !clientSettingOpen
        focusText(null)
        moduleList.cancelBinding()
        settingsPanel.closeOverlayCard()
        if (clientSettingOpen) {
            val modules = modulesOf(Category.ClientSetting)
            val remembered = savedClientModule
            val target = if (remembered != null && modules.contains(remembered)) {
                remembered
            } else {
                modules.firstOrNull { it.name == "Client" } ?: modules.firstOrNull()
            }
            selectedModule = target
            savedClientModule = target
            clientSettingPage.onOpen()
        } else {
            selectedModule = defaultModuleFor(currentCategory)
            savedModule = selectedModule
        }
        settingsPanel.onModuleChanged()
        onClientTabChanged()
    }

    internal fun onClientTabChanged() {
        settingsPanel.closeOverlayCard()
        settingsPanel.setClientSettingLayout(clientSettingOpen && clientSettingPage.currentTab == ClientSettingTab.CLIENT)
    }

    internal fun onConfigReloaded() {
        settingsPanel.closeOverlayCard()
        settingsPanel.onModuleChanged()
        (Oxygen.moduleManager.getModule("Client") as? Client)?.refreshFontsAsync()
    }

    internal fun selectModule(module: Module) {
        if (selectedModule === module) return
        focusText(null)
        moduleList.cancelBinding()
        selectedModule = module
        if (module.category == Category.ClientSetting) {
            savedClientModule = module
        } else {
            savedModule = module
        }
        settingsPanel.onModuleChanged()
    }

    internal fun toggleModule(module: Module) {
        if (module.noSetToggle) return
        module.toggle = !module.toggle
    }

    internal fun focusText(editor: FlatTextEditor?) {
        val previous = focusedEditor
        if (previous === editor) return
        previous?.onFocusLost()
        focusedEditor = editor
    }

    internal fun openPopup(newPopup: FlatPopup) {
        focusText(null)
        moduleList.cancelBinding()
        popup = newPopup
    }

    internal fun closePopup() {
        popup = null
    }

    internal fun approach(current: Float, target: Float, speed: Float = 14f): Float {
        val factor = (dt * speed).coerceIn(0f, 1f)
        return current + (target - current) * factor
    }

    internal fun modulesOf(category: Category): List<Module> =
        Oxygen.moduleManager.modules.filter { it.category == category }

    internal fun defaultModuleFor(category: Category): Module? {
        val modules = modulesOf(category)
        return modules.firstOrNull { it.toggle } ?: modules.firstOrNull()
    }

    companion object {
        private var savedCategory: Category? = null
        private var savedModule: Module? = null
        private var savedClientModule: Module? = null
        private var shaderErrorReported = false
    }
}
