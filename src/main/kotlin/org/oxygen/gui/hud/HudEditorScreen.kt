package org.oxygen.gui.hud

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.flat.FlatMetrics
import org.oxygen.gui.clickgui.flat.FlatRect
import org.oxygen.gui.clickgui.flat.FlatTheme
import org.oxygen.gui.clickgui.flat.FlatUi
import org.oxygen.gui.clickgui.flat.alphaOf
import org.oxygen.gui.clickgui.flat.lerpColor
import org.oxygen.gui.clickgui.flat.withAlpha
import org.oxygen.module.modules.client.ClickGui
import org.oxygen.utils.render.ColorUtils
import org.oxygen.utils.render.GuiRenderUtils
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import kotlin.math.abs
import kotlin.math.max

class HudEditorScreen : GuiScreen() {

    private var dragging: HudElement? = null
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f
    private var hovered: HudElement? = null
    private var snapX = false
    private var snapY = false

    private val switchUi = FlatUi()
    private val switchPalette = FlatTheme.DARK
    private var switchClickRect = FlatRect(0f, 0f, 0f, 0f)
    private var switchHover = 0f
    private var lastFrameMs = 0L

    override fun initGui() {
        HudManager.editorOpen = true
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        drawDefaultBackground()
        val sr = ScaledResolution(mc)
        val mx = mouseX.toFloat()
        val my = mouseY.toFloat()

        HudManager.renderAll(sr)

        drawGuides(sr)
        drawSelection(mx, my)

        val fontmanager = Oxygen.fontmanager
        val title = "HUD Editor"
        fontmanager.font(22).drawString(
            title,
            sr.scaledWidth / 2f - fontmanager.font(22).getStringWidth(title) / 2f,
            8f, ColorUtils.WHITE.color
        )
        val hint = "左键拖动 · 右键显隐 · ESC 退出"
        fontmanager.font(14).drawString(
            hint,
            sr.scaledWidth / 2f - fontmanager.font(14).getStringWidth(hint) / 2f,
            sr.scaledHeight - 20f, ColorUtils.GREY.color
        )

        drawSwitch(sr, mx, my)

        super.drawScreen(mouseX, mouseY, partialTicks)
    }

    private fun drawSwitch(sr: ScaledResolution, mxLogical: Float, myLogical: Float) {
        val now = System.currentTimeMillis()
        val dt = if (lastFrameMs == 0L) 0.016f else ((now - lastFrameMs).coerceIn(0L, 50L) / 1000f)
        lastFrameMs = now

        val ui = switchUi
        ui.update(sr)
        val pal = switchPalette
        val mx = ui.toVirtualX(mxLogical)
        val my = ui.toVirtualY(myLogical)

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
        val pillY = FlatMetrics.STAGE_H - 104f - pillH
        val seg1 = FlatRect(pillX + pillPad, pillY + pillPad, seg1W, segH)
        val seg2 = FlatRect(seg1.right, pillY + pillPad, seg2W, segH)
        switchClickRect = seg1

        val hovered = seg1.contains(mx, my, 2f)
        switchHover += ((if (hovered) 1f else 0f) - switchHover) * (dt * 16f).coerceIn(0f, 1f)

        GlStateManager.pushMatrix()
        GlStateManager.translate(ui.originX, ui.originY, 0f)
        GlStateManager.scale(ui.scale, ui.scale, 1f)
        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        try {
            ui.drawSoftShadow(pillX, pillY, pillW, pillH, pillH / 2f, pal.windowShadowRgb, 0.34f, 8f, 4f, 6)
            ui.drawRoundedRect(pillX, pillY, pillW, pillH, pillH / 2f, pal.window)
            ui.drawRoundedOutline(pillX, pillY, pillW, pillH, pillH / 2f, pal.windowBorder, 1f)
            ui.drawRoundedOutline(
                pillX + 1f, pillY + 1f, pillW - 2f, pillH - 2f, pillH / 2f - 1f, pal.cardBorder, 0.8f
            )

            ui.drawSoftShadow(seg2.x, seg2.y, seg2.w, seg2.h, segH / 2f, pal.accentShadowRgb, 0.24f, 4f, 3f, 4)
            ui.drawRoundedRect(seg2.x, seg2.y, seg2.w, seg2.h, segH / 2f, pal.accent)
            ui.drawTextCentered(14, label2, seg2.cx, seg2.cy, FlatTheme.WHITE, tracking)

            val e = switchHover
            if (e > 0.01f) {
                ui.drawRoundedRect(
                    seg1.x, seg1.y, seg1.w, seg1.h, segH / 2f,
                    withAlpha(pal.accentSoft, (alphaOf(pal.accentSoft) / 255f) * e)
                )
            }
            ui.drawTextCentered(14, label1, seg1.cx, seg1.cy, lerpColor(pal.ink2, pal.accentDeep, e), tracking)
        } finally {
            ui.clearScissor()
            GlStateManager.color(1f, 1f, 1f, 1f)
            GlStateManager.enableDepth()
            GlStateManager.popMatrix()
        }
    }

    private fun drawGuides(sr: ScaledResolution) {
        if (dragging == null) {
            return
        }
        val guideColor = ColorUtils.AZURE.color
        if (snapX) {
            val centerX = sr.scaledWidth / 2f
            RenderUtil.drawRect(centerX.toDouble(), 0.0, (centerX + 1f).toDouble(), sr.scaledHeight.toDouble(), guideColor)
        }
        if (snapY) {
            val centerY = sr.scaledHeight / 2f
            RenderUtil.drawRect(0.0, centerY.toDouble(), sr.scaledWidth.toDouble(), (centerY + 1f).toDouble(), guideColor)
        }
    }

    private fun drawSelection(mx: Float, my: Float) {
        hovered = null
        HudManager.elements.forEach { element ->
            if (element.width > 0f && element.contains(mx, my)) {
                hovered = element
            }
        }

        HudManager.elements.forEach { element ->
            val active = element === hovered || element === dragging
            if (element.width > 0f && element.visible) {
                if (active) {
                    GuiRenderUtils.drawRoundedRect(
                        element.x - 3f, element.y - 3f,
                        element.width + 6f, element.height + 6f,
                        3f, RenderUtil.reAlpha(ColorUtils.WHITE.color, 0.06f),
                        1f, if (element === dragging) ColorUtils.AZURE.color else RenderUtil.reAlpha(ColorUtils.WHITE.color, 0.75f)
                    )
                    drawLabel(element)
                }
            } else {
                GuiRenderUtils.drawRoundedRect(
                    element.x - 3f, element.y - 3f,
                    element.width + 6f, element.height + 6f,
                    3f, RenderUtil.reAlpha(ColorUtils.BLACK.color, 0.35f),
                    1f, if (active) ColorUtils.AZURE.color else RenderUtil.reAlpha(ColorUtils.GREY.color, 0.6f)
                )
                if (element.width > 0f) {
                    drawLabel(element, hidden = true)
                }
            }
        }
    }

    private fun drawLabel(element: HudElement, hidden: Boolean = false) {
        val color = if (hidden) RenderUtil.reAlpha(ColorUtils.GREY.color, 0.9f) else ColorUtils.WHITE.color
        Oxygen.fontmanager.font(14).drawString(element.displayName, element.x, element.y - 14f, color)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton == 0 &&
            switchClickRect.contains(
                switchUi.toVirtualX(mouseX.toFloat()),
                switchUi.toVirtualY(mouseY.toFloat()), 2f
            )
        ) {
            mc.displayGuiScreen(ClickGui.flatGUI)
            return
        }
        val element = hovered
        if (element != null) {
            if (mouseButton == 0) {
                dragging = element
                dragOffsetX = element.x - mouseX
                dragOffsetY = element.y - mouseY
            } else if (mouseButton == 1) {
                if (!element.placed) {
                    element.placeDefault(element.x, element.y, ScaledResolution(mc))
                }
                element.visible = !element.visible
                HudManager.save()
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun mouseClickMove(mouseX: Int, mouseY: Int, clickedMouseButton: Int, timeSinceLastClick: Long) {
        val element = dragging
        if (element != null) {
            val sr = ScaledResolution(mc)
            val nx = mouseX + dragOffsetX
            val ny = mouseY + dragOffsetY
            val halfW = sr.scaledWidth / 2f
            val halfH = sr.scaledHeight / 2f

            var sx = nx.toFloat()
            var sy = ny.toFloat()
            snapX = abs(nx + element.width / 2f - halfW) < SNAP_THRESHOLD
            if (snapX) {
                sx = halfW - element.width / 2f
            }
            snapY = abs(ny + element.height / 2f - halfH) < SNAP_THRESHOLD
            if (snapY) {
                sy = halfH - element.height / 2f
            }
            element.moveTo(sx, sy, sr.scaledWidth.toFloat(), sr.scaledHeight.toFloat())
        }
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        if (dragging != null) {
            dragging = null
            snapX = false
            snapY = false
            HudManager.save()
        }
        super.mouseReleased(mouseX, mouseY, state)
    }

    override fun onGuiClosed() {
        HudManager.editorOpen = false
        HudManager.save()
        super.onGuiClosed()
    }

    override fun doesGuiPauseGame(): Boolean = false

    companion object {
        private const val SNAP_THRESHOLD = 4f
    }
}
