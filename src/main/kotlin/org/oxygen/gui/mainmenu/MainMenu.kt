package org.oxygen.gui.mainmenu

import org.oxygen.Oxygen
import org.oxygen.gui.accounts.AccountsScreen
import org.oxygen.module.modules.client.ClickGui
import org.oxygen.gui.font.OFontRenderer
import org.oxygen.utils.Lang
import org.oxygen.utils.Assets
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.audio.PositionedSoundRecord
import net.minecraft.client.gui.GuiMultiplayer
import net.minecraft.client.gui.GuiOptions
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiSelectWorld
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.ResourceLocation
import net.minecraftforge.fml.client.GuiModList
import org.lwjgl.opengl.GL11
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class MainMenu : GuiScreen() {

    private enum class Action {
        SINGLEPLAYER,
        MULTIPLAYER,
        SETTINGS,
        MODLIST,
        ACCOUNT,
        CLICKGUI,
        EXIT
    }

    private data class NavItem(
        val action: Action,
        val labelKey: String,
        val icon: String,
        val reserved: Boolean = false
    ) {
        val label: String get() = Lang.tr(labelKey)
    }

    private data class View(val scale: Float, val originX: Float, val originY: Float)

    private val navItems = listOf(
        NavItem(Action.SINGLEPLAYER, "menu.singleplayer", ICON_PERSON),
        NavItem(Action.MULTIPLAYER, "menu.multiplayer", ICON_GROUPS),
        NavItem(Action.SETTINGS, "menu.options", ICON_TUNE),
        NavItem(Action.MODLIST, "menu.mods", ICON_EXTENSION),
        NavItem(Action.ACCOUNT, "menu.account", ICON_ACCOUNT),
        NavItem(Action.CLICKGUI, "menu.clickgui", ICON_CLICKGUI)
    )

    private val hoverAmount = FloatArray(navItems.size)
    private var exitHover = 0f

    private var lastFrameMs = 0L

    private var pxPerUnit = 1f

    private var viewScale = 1f
    private var viewOriginX = 0f
    private var viewOriginY = 0f

    private val uiFontCache = HashMap<Int, OFontRenderer>()
    private val iconFontCache = HashMap<Int, OFontRenderer>()
    private var fontRevision = -1

    override fun initGui() {
        super.initGui()
        lastFrameMs = 0L
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val sr = ScaledResolution(mc)
        val view = viewOf(sr)
        viewScale = view.scale
        viewOriginX = view.originX
        viewOriginY = view.originY
        pxPerUnit = view.scale * sr.scaleFactor

        RenderUtil.renderImage(Resource.getFlatBackground(), 0, 0, sr.scaledWidth, sr.scaledHeight)

        val mx = (mouseX - view.originX) / view.scale
        val my = (mouseY - view.originY) / view.scale

        val now = System.currentTimeMillis()
        val dt = if (lastFrameMs == 0L) 0.016f else ((now - lastFrameMs).coerceIn(0L, 50L) / 1000f)
        lastFrameMs = now

        val exitHovered = isInCircle(mx, my, EXIT_CX, EXIT_CY, 16.5f)
        exitHover = approach(exitHover, if (exitHovered) 1f else 0f, dt * 14f)

        for (i in navItems.indices) {
            val bx = navLeft(i)
            val hovered = mx >= bx && mx <= bx + NAV_W &&
                    my >= NAV_TOP - 6f && my <= NAV_TOP + NAV_H
            hoverAmount[i] = approach(hoverAmount[i], if (hovered) 1f else 0f, dt * 14f)
        }

        GlStateManager.pushMatrix()
        GlStateManager.translate(view.originX, view.originY, 0f)
        GlStateManager.scale(view.scale, view.scale, 1f)
        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        try {
            drawTopPill()
            drawExitButton()
            drawLogo()
            drawNavButtons()
            drawFooter()
        } finally {
            GlStateManager.color(1f, 1f, 1f, 1f)
            GlStateManager.enableDepth()
            GlStateManager.popMatrix()
        }

        super.drawScreen(mouseX, mouseY, partialTicks)
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton == 0) {
            val sr = ScaledResolution(mc)
            val view = viewOf(sr)
            val mx = (mouseX - view.originX) / view.scale
            val my = (mouseY - view.originY) / view.scale

            if (isInCircle(mx, my, EXIT_CX, EXIT_CY, 16.5f)) {
                playClick()
                mc.shutdown()
                return
            }

            for (i in navItems.indices) {
                val bx = navLeft(i)
                if (mx >= bx && mx <= bx + NAV_W &&
                    my >= NAV_TOP - 4f && my <= NAV_TOP + NAV_H
                ) {
                    playClick()
                    handleAction(navItems[i].action)
                    return
                }
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    private fun handleAction(action: Action) {
        when (action) {
            Action.SINGLEPLAYER -> mc.displayGuiScreen(GuiSelectWorld(this))
            Action.MULTIPLAYER -> mc.displayGuiScreen(GuiMultiplayer(this))
            Action.SETTINGS -> mc.displayGuiScreen(GuiOptions(this, mc.gameSettings))
            Action.MODLIST -> mc.displayGuiScreen(GuiModList(this))
            Action.ACCOUNT -> mc.displayGuiScreen(AccountsScreen(this))
            Action.CLICKGUI -> mc.displayGuiScreen(ClickGui.flatGUI)
            Action.EXIT -> mc.shutdown()
        }
    }

    private fun drawTopPill() {
        val text = "MINECRAFT 1.8.9 · FORGE"
        val tracking = 0.16f * (17f * 0.5f)
        val textWidth = trackedWidthVirtual(17, text, tracking)

        val x = 21f
        val y = 18f
        val height = 26f
        val radius = height / 2f
        val dotRadius = 2.25f
        val dotGap = 6f
        val padding = 12f
        val width = padding + dotRadius * 2f + dotGap + textWidth + padding

        drawSoftShadow(x, y, width, height, radius, CARD_SHADOW_RGB, 0.08f, 2.5f, 1.4f)
        drawRoundedRect(x, y, width, height, radius, CARD_FILL)
        drawRoundedOutline(x, y, width, height, radius, CARD_BORDER, 0.5f)

        val centerY = y + height / 2f
        drawCircle(x + padding + dotRadius, centerY, dotRadius, ACCENT)

        val textX = x + padding + dotRadius * 2f + dotGap
        drawTrackedTextLeft(17, text, textX, centerY, PILL_TEXT, tracking)
    }

    private fun drawExitButton() {
        val e = ease(exitHover)
        val cx = EXIT_CX
        val cy = EXIT_CY - 1.5f * e
        val radius = 15.5f

        val fill = lerpColor(CARD_FILL, EXIT_HOVER_FILL, e)
        val border = lerpColor(CARD_BORDER, EXIT_HOVER_FILL, e)
        val iconColor = lerpColor(EXIT_ICON, WHITE, e)
        val shadowColor = lerpRgb(CARD_SHADOW_RGB, EXIT_HOVER_SHADOW_RGB, e)

        drawSoftShadow(cx - radius, cy - radius, radius * 2f, radius * 2f, radius,
            shadowColor, 0.10f + 0.22f * e, 2.5f + 5f * e, 1.5f)
        drawCircle(cx, cy, radius, fill)
        drawCircleOutline(cx, cy, radius, border, 0.5f)
        drawIconCentered(42, ICON_POWER, cx, cy, iconColor)
    }

    private fun drawLogo() {
        drawSoftShadow(LOGO_X, LOGO_Y, LOGO_W, LOGO_H, LOGO_R, CARD_SHADOW_RGB, 0.10f, 4f, 2f)
        drawRoundedRect(LOGO_X, LOGO_Y, LOGO_W, LOGO_H, LOGO_R, CARD_FILL)
        drawRoundedOutline(LOGO_X, LOGO_Y, LOGO_W, LOGO_H, LOGO_R, CARD_BORDER, 0.5f)

        drawRoundedOutline(
            LOGO_X + FRAME_INSET, LOGO_Y + FRAME_INSET,
            LOGO_W - FRAME_INSET * 2f, LOGO_H - FRAME_INSET * 2f,
            FRAME_RADIUS, LOGO_FRAME_COLOR, 1f
        )

        val centerX = LOGO_X + LOGO_W / 2f
        val centerY = LOGO_Y + LOGO_H / 2f

        val titleTracking = 0.13f * (108f * 0.5f)
        drawTrackedCentered(108, "OXYGEN", centerX, centerY - 10.5f, TITLE_COLOR, titleTracking)

        val subTracking = 0.32f * (19f * 0.5f)
        drawTrackedCentered(
            19, "MINECRAFT 1.8.9 · BY TH3RA1NB0W",
            centerX, centerY + 32f, SUBTITLE_COLOR, subTracking
        )
    }

    private fun drawNavButtons() {
        for (i in navItems.indices) {
            val item = navItems[i]
            val e = ease(hoverAmount[i])
            val bx = navLeft(i)
            val by = NAV_TOP - 3f * e

            val baseFill = if (item.reserved) RESERVED_FILL else CARD_FILL
            val hoverFill = if (item.reserved) RESERVED_ACCENT else ACCENT
            val fill = lerpColor(baseFill, hoverFill, e)
            val border = lerpColor(CARD_BORDER, hoverFill, e)
            val shadowColor = lerpRgb(CARD_SHADOW_RGB, HOVER_SHADOW_RGB, e)

            drawSoftShadow(
                bx, by, NAV_W, NAV_H, NAV_R,
                shadowColor, 0.10f + 0.20f * e, 3f + 5f * e, 2f
            )
            drawRoundedRect(bx, by, NAV_W, NAV_H, NAV_R, fill)
            drawRoundedOutline(bx, by, NAV_W, NAV_H, NAV_R, border, 0.5f)

            val cx = bx + NAV_W / 2f
            val iconCy = by + 27.25f
            val chipBase = if (item.reserved) RESERVED_ICON_CHIP else ICON_CHIP
            val chipColor = lerpColor(chipBase, HOVER_ICON_CHIP, e)
            val iconBase = if (item.reserved) RESERVED_ICON_COLOR else ICON_COLOR
            val iconColor = lerpColor(iconBase, WHITE, e)
            val labelBase = if (item.reserved) RESERVED_LABEL_COLOR else LABEL_COLOR
            val labelColor = lerpColor(labelBase, WHITE, e)

            drawCircle(cx, iconCy, 16f, chipColor)
            drawIconCentered(50, item.icon, cx, iconCy, iconColor)
            drawCenteredText(26, item.label, cx, by + 56f, labelColor)

            if (item.reserved) {
                drawReservedBadge(bx, by)
            }
        }
    }

    private fun drawReservedBadge(btnX: Float, btnY: Float) {
        val text = Lang.tr("menu.reserved")
        val tracking = 0.10f * (15f * 0.5f)
        val textWidth = trackedWidthVirtual(15, text, tracking)
        val height = 12f
        val width = textWidth + 11f
        val radius = height / 2f
        val x = btnX + NAV_W - 8.5f - width
        val y = btnY + 7.5f

        drawRoundedRect(x, y, width, height, radius, BADGE_BG)
        drawTrackedCentered(15, text, x + width / 2f, y + height / 2f, BADGE_TEXT, tracking)
    }

    private fun drawFooter() {
        val tracking = 0.24f * (15f * 0.5f)
        drawTrackedCentered(
            15, "OXYGEN CLIENT · v" + Oxygen.VERSION,
            BASE_W / 2f, BASE_H - 19.5f, FOOTER_COLOR, tracking
        )
    }

    private inline fun withNativeTextMatrix(block: () -> Unit) {
        GlStateManager.pushMatrix()
        GlStateManager.scale(1f / viewScale, 1f / viewScale, 1f)
        GlStateManager.translate(-viewOriginX, -viewOriginY, 0f)
        try {
            block()
        } finally {
            GlStateManager.popMatrix()
        }
    }

    private fun nativeX(vx: Float): Float = viewOriginX + vx * viewScale

    private fun nativeY(vy: Float): Float = viewOriginY + vy * viewScale

    private fun scaledFontSize(baseSize: Int): Int = max(1, (baseSize * viewScale).roundToInt())

    private fun syncFontRevision() {
        val revision = Oxygen.fontmanager.revision
        if (fontRevision != revision) {
            fontRevision = revision
            uiFontCache.clear()
            iconFontCache.clear()
        }
    }

    private fun uiFont(baseSize: Int, scale: Float): OFontRenderer {
        syncFontRevision()
        val size = max(1, (baseSize * scale).roundToInt())
        return uiFontCache.getOrPut(size) { Oxygen.fontmanager.font(size) }
    }

    private fun iconFont(baseSize: Int, scale: Float): OFontRenderer {
        syncFontRevision()
        val size = max(1, (baseSize * scale).roundToInt())
        return iconFontCache.getOrPut(size) { Oxygen.fontmanager.getFont("icons.ttf", size) }
    }

    private fun virtualFont(baseSize: Int): OFontRenderer = Oxygen.fontmanager.font(baseSize)

    private fun drawCenteredText(baseSize: Int, text: String, vcx: Float, vcy: Float, color: Int) {
        val font = uiFont(baseSize, viewScale)
        val cx = nativeX(vcx)
        val cy = nativeY(vcy)
        val width = font.getStringWidth(text)
        withNativeTextMatrix {
            font.drawString(text, cx - width / 2f + 1f, cy - font.getHeight() * 0.51f, color)
        }
    }

    private fun trackedWidth(font: OFontRenderer, text: String, tracking: Float): Float {
        var width = 0f
        var count = 0
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val glyph = String(Character.toChars(codePoint))
            width += font.getStringWidth(glyph)
            count++
            index += Character.charCount(codePoint)
        }
        if (count > 1) {
            width += tracking * (count - 1)
        }
        return width
    }

    private fun trackedWidthVirtual(baseSize: Int, text: String, tracking: Float): Float =
        trackedWidth(virtualFont(baseSize), text, tracking)

    private fun drawTrackedInternal(
        font: OFontRenderer, text: String, x: Float, y: Float, color: Int, tracking: Float
    ) {
        var penX = x
        var index = 0
        var first = true
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val glyph = String(Character.toChars(codePoint))
            if (!first) {
                penX += tracking
            }
            font.drawString(glyph, penX, y, color)
            penX += font.getStringWidth(glyph)
            first = false
            index += Character.charCount(codePoint)
        }
    }

    private fun drawTrackedTextLeft(
        baseSize: Int, text: String, vx: Float, vcy: Float, color: Int, tracking: Float
    ) {
        val font = uiFont(baseSize, viewScale)
        val nx = nativeX(vx)
        val ny = nativeY(vcy) - font.getHeight() * 0.51f
        val nativeTracking = tracking * viewScale
        withNativeTextMatrix {
            drawTrackedInternal(font, text, nx, ny, color, nativeTracking)
        }
    }

    private fun drawTrackedCentered(
        baseSize: Int, text: String, vcx: Float, vcy: Float, color: Int, tracking: Float
    ) {
        val font = uiFont(baseSize, viewScale)
        val nativeTracking = tracking * viewScale
        val width = trackedWidth(font, text, nativeTracking)
        val nx = nativeX(vcx)
        val ny = nativeY(vcy)
        withNativeTextMatrix {
            drawTrackedInternal(
                font, text,
                nx - width / 2f + 1f, ny - font.getHeight() * 0.51f,
                color, nativeTracking
            )
        }
    }

    private fun drawIconCentered(baseSize: Int, icon: String, vcx: Float, vcy: Float, color: Int) {
        val font = iconFont(baseSize, viewScale)
        val em = scaledFontSize(baseSize) * 0.5f
        val cx = nativeX(vcx)
        val cy = nativeY(vcy)
        val width = font.getStringWidth(icon)
        withNativeTextMatrix {
            font.drawString(icon, cx - width / 2f + 1f, cy - 0.60f * em, color)
        }
    }

    private fun drawSoftShadow(
        x: Float, y: Float, w: Float, h: Float, radius: Float,
        colorRgb: Int, strength: Float, offsetY: Float, spreadStep: Float
    ) {
        if (w <= 0f || h <= 0f || strength <= 0.001f) {
            return
        }
        val layers = 5
        val weights = floatArrayOf(0.30f, 0.24f, 0.19f, 0.15f, 0.12f)
        for (i in layers downTo 1) {
            val spread = i * spreadStep
            val alpha = strength * weights[i - 1]
            val color = withAlphaFloat(colorRgb, alpha)
            drawRoundedRect(
                x - spread, y - spread + offsetY,
                w + spread * 2f, h + spread * 2f,
                radius + spread, color
            )
        }
    }

    private fun drawRoundedRect(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int) {
        if (w <= 0f || h <= 0f) {
            return
        }
        val a = ((color ushr 24) and 0xFF) / 255f
        if (a <= 0.001f) {
            return
        }
        val r = min(radius, min(w, h) / 2f).coerceAtLeast(0f)
        withShapeState {
            setColor(color)
            if (r <= 0.01f) {
                GL11.glBegin(GL11.GL_QUADS)
                quad(x, y, x + w, y + h)
                GL11.glEnd()
            } else {
                GL11.glBegin(GL11.GL_QUADS)
                quad(x + r, y, x + w - r, y + h)
                quad(x, y + r, x + r, y + h - r)
                quad(x + w - r, y + r, x + w, y + h - r)
                GL11.glEnd()
                cornerFan(x + r, y + r, r, 180.0, 270.0)
                cornerFan(x + w - r, y + r, r, 270.0, 360.0)
                cornerFan(x + w - r, y + h - r, r, 0.0, 90.0)
                cornerFan(x + r, y + h - r, r, 90.0, 180.0)
            }
        }
    }

    private fun drawRoundedOutline(
        x: Float, y: Float, w: Float, h: Float, radius: Float, color: Int, widthVirtual: Float
    ) {
        if (w <= 0f || h <= 0f) {
            return
        }
        val r = min(radius, min(w, h) / 2f).coerceAtLeast(0f)
        val segments = max(4, ceil(r * 1.5f).toInt())
        val widthPx = (widthVirtual * pxPerUnit).coerceAtLeast(1f)
        withShapeState {
            setColor(color)
            GL11.glEnable(GL11.GL_LINE_SMOOTH)
            GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST)
            GL11.glLineWidth(widthPx)
            GL11.glBegin(GL11.GL_LINE_LOOP)
            addArcPoints(x + r, y + r, r, 180.0, 270.0, segments)
            addArcPoints(x + w - r, y + r, r, 270.0, 360.0, segments)
            addArcPoints(x + w - r, y + h - r, r, 0.0, 90.0, segments)
            addArcPoints(x + r, y + h - r, r, 90.0, 180.0, segments)
            GL11.glEnd()
            GL11.glLineWidth(1f)
            GL11.glDisable(GL11.GL_LINE_SMOOTH)
        }
    }

    private fun drawCircle(cx: Float, cy: Float, radius: Float, color: Int) {
        if (radius <= 0f) {
            return
        }
        val a = ((color ushr 24) and 0xFF) / 255f
        if (a <= 0.001f) {
            return
        }
        val segments = max(16, ceil(radius * 2.5f).toInt())
        withShapeState {
            setColor(color)
            GL11.glBegin(GL11.GL_TRIANGLE_FAN)
            GL11.glVertex2f(cx, cy)
            for (i in 0..segments) {
                val angle = Math.PI * 2.0 * i / segments
                GL11.glVertex2f(cx + cos(angle).toFloat() * radius, cy + sin(angle).toFloat() * radius)
            }
            GL11.glEnd()
        }
    }

    private fun drawCircleOutline(cx: Float, cy: Float, radius: Float, color: Int, widthVirtual: Float) {
        val segments = max(16, ceil(radius * 2.5f).toInt())
        val widthPx = (widthVirtual * pxPerUnit).coerceAtLeast(1f)
        withShapeState {
            setColor(color)
            GL11.glEnable(GL11.GL_LINE_SMOOTH)
            GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST)
            GL11.glLineWidth(widthPx)
            GL11.glBegin(GL11.GL_LINE_LOOP)
            for (i in 0 until segments) {
                val angle = Math.PI * 2.0 * i / segments
                GL11.glVertex2f(cx + cos(angle).toFloat() * radius, cy + sin(angle).toFloat() * radius)
            }
            GL11.glEnd()
            GL11.glLineWidth(1f)
            GL11.glDisable(GL11.GL_LINE_SMOOTH)
        }
    }

    private inline fun withShapeState(block: () -> Unit) {
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        val hadCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.disableTexture2D()
        GlStateManager.disableCull()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        try {
            block()
        } finally {
            GlStateManager.color(1f, 1f, 1f, 1f)
            if (hadTexture) GlStateManager.enableTexture2D()
            if (hadCull) GlStateManager.enableCull() else GlStateManager.disableCull()
        }
    }

    private fun quad(x1: Float, y1: Float, x2: Float, y2: Float) {
        GL11.glVertex2f(x1, y1)
        GL11.glVertex2f(x1, y2)
        GL11.glVertex2f(x2, y2)
        GL11.glVertex2f(x2, y1)
    }

    private fun cornerFan(cx: Float, cy: Float, radius: Float, startDeg: Double, endDeg: Double) {
        val segments = max(4, ceil(radius * 1.5f).toInt())
        GL11.glBegin(GL11.GL_TRIANGLE_FAN)
        GL11.glVertex2f(cx, cy)
        for (i in segments downTo 0) {
            val angle = Math.toRadians(startDeg + (endDeg - startDeg) * i / segments)
            GL11.glVertex2f(
                cx + cos(angle).toFloat() * radius,
                cy + sin(angle).toFloat() * radius
            )
        }
        GL11.glEnd()
    }

    private fun addArcPoints(
        cx: Float, cy: Float, radius: Float, startDeg: Double, endDeg: Double, segments: Int
    ) {
        for (i in 0..segments) {
            val angle = Math.toRadians(startDeg + (endDeg - startDeg) * i / segments)
            GL11.glVertex2f(
                cx + cos(angle).toFloat() * radius,
                cy + sin(angle).toFloat() * radius
            )
        }
    }

    private fun setColor(color: Int) {
        val a = ((color ushr 24) and 0xFF) / 255f
        val r = ((color shr 16) and 0xFF) / 255f
        val g = ((color shr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        GlStateManager.color(r, g, b, a)
    }

    private fun viewOf(sr: ScaledResolution): View {
        val scale = min(sr.scaledWidth / BASE_W, sr.scaledHeight / BASE_H)
        val originX = (sr.scaledWidth - BASE_W * scale) / 2f
        val originY = (sr.scaledHeight - BASE_H * scale) / 2f
        return View(scale, originX, originY)
    }

    private fun navLeft(index: Int): Float = NAV_LEFT + index * (NAV_W + NAV_GAP)

    private fun isInCircle(px: Float, py: Float, cx: Float, cy: Float, radius: Float): Boolean {
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy <= radius * radius
    }

    private fun approach(current: Float, target: Float, factor: Float): Float =
        current + (target - current) * factor.coerceIn(0f, 1f)

    private fun ease(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        val inv = 1f - x
        return 1f - inv * inv * inv
    }

    private fun withAlphaFloat(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (color and 0xFFFFFF) or (a shl 24)
    }

    private fun scaleAlpha(color: Int, factor: Float): Int {
        val a = (((color ushr 24) and 0xFF) * factor.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        return (color and 0xFFFFFF) or (a shl 24)
    }

    private fun lerpColor(from: Int, to: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val a = lerpChannel((from ushr 24) and 0xFF, (to ushr 24) and 0xFF, k)
        val r = lerpChannel((from shr 16) and 0xFF, (to shr 16) and 0xFF, k)
        val g = lerpChannel((from shr 8) and 0xFF, (to shr 8) and 0xFF, k)
        val b = lerpChannel(from and 0xFF, to and 0xFF, k)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun lerpRgb(from: Int, to: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val r = lerpChannel((from shr 16) and 0xFF, (to shr 16) and 0xFF, k)
        val g = lerpChannel((from shr 8) and 0xFF, (to shr 8) and 0xFF, k)
        val b = lerpChannel(from and 0xFF, to and 0xFF, k)
        return (r shl 16) or (g shl 8) or b
    }

    private fun lerpChannel(from: Int, to: Int, t: Float): Int =
        (from + (to - from) * t).roundToInt().coerceIn(0, 255)

    private fun playClick() {
        mc.soundHandler.playSound(
            PositionedSoundRecord.create(ResourceLocation("gui.button.press"), 1.0f)
        )
    }

    object Resource {
        private const val MAIN_PATH = "mainmenu/mainmenu.jpg"
        private const val FLAT_PATH = "mainmenu/mainmenu_flat_bg.jpg"

        @JvmStatic
        fun getMainMenu(): ResourceLocation = Assets.texture(MAIN_PATH)

        @JvmStatic
        fun getFlatBackground(): ResourceLocation = Assets.texture(FLAT_PATH)
    }

    companion object {
        private const val BASE_W = 960f
        private const val BASE_H = 540f

        private const val LOGO_X = 315f
        private const val LOGO_Y = 123f
        private const val LOGO_W = 330f
        private const val LOGO_H = 118f
        private const val LOGO_R = 22f
        private const val FRAME_INSET = 7f
        private const val FRAME_RADIUS = 17f

        private const val NAV_W = 130f
        private const val NAV_H = 74f
        private const val NAV_GAP = 14f
        private const val NAV_BOTTOM = 59f
        private const val NAV_TOP = BASE_H - NAV_BOTTOM - NAV_H
        private const val NAV_LEFT = (BASE_W - (NAV_W * 6f + NAV_GAP * 5f)) / 2f
        private const val NAV_R = 15f

        private const val EXIT_RADIUS = 15.5f
        private const val EXIT_CX = BASE_W - 21f - EXIT_RADIUS
        private const val EXIT_CY = 16f + EXIT_RADIUS

        private const val ICON_PERSON = "\ue7fd"
        private const val ICON_GROUPS = "\uf233"
        private const val ICON_TUNE = "\ue429"
        private const val ICON_EXTENSION = "\ue87b"
        private const val ICON_ACCOUNT = "\uf20b"
        private const val ICON_CLICKGUI = "\ue871"
        private const val ICON_POWER = "\uf8c7"

        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val CARD_FILL = 0xE6F8FBFF.toInt()
        private const val CARD_BORDER = 0xD1FFFFFF.toInt()
        private const val CARD_SHADOW_RGB = 0x2C447A
        private const val HOVER_SHADOW_RGB = 0x506EE8

        private const val ACCENT = 0xFF6B8AF6.toInt()
        private const val RESERVED_FILL = 0xD1F4F7FD.toInt()
        private const val RESERVED_ACCENT = 0xFF8A9DF3.toInt()
        private const val RESERVED_ICON_CHIP = 0xFFE9EEF8.toInt()
        private const val RESERVED_ICON_COLOR = 0xFF8F9FBE.toInt()
        private const val RESERVED_LABEL_COLOR = 0xFF7F8DA8.toInt()

        private const val ICON_CHIP = 0xFFE7EFFF.toInt()
        private const val ICON_COLOR = 0xFF4F6FE8.toInt()
        private const val HOVER_ICON_CHIP = 0x38FFFFFF.toInt()
        private const val LABEL_COLOR = 0xFF3C4B6D.toInt()

        private const val TITLE_COLOR = 0xFF34425F.toInt()
        private const val SUBTITLE_COLOR = 0xFF7B89A8.toInt()
        private const val LOGO_FRAME_COLOR = 0x3D6C8AF7

        private const val PILL_TEXT = 0xFF657795.toInt()
        private const val FOOTER_COLOR = 0x853E4F71.toInt()

        private const val EXIT_ICON = 0xFF50628A.toInt()
        private const val EXIT_HOVER_FILL = 0xFFF58272.toInt()
        private const val EXIT_HOVER_SHADOW_RGB = 0xC6685C

        private const val BADGE_BG = 0xFFE6EDFF.toInt()
        private const val BADGE_TEXT = 0xFF5F7AD6.toInt()
    }
}
