package org.oxygen.gui.hud

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.flat.FlatUi
import org.oxygen.gui.clickgui.flat.scaleAlpha
import org.oxygen.module.modules.client.Client
import org.oxygen.module.modules.client.Notification
import org.oxygen.module.modules.client.Notification.NotificationType
import org.oxygen.module.modules.client.HUD
import org.oxygen.utils.render.BlurEngine
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

class NotificationHudElement(private val client: Client) :
    HudElement("notification", "Notification", 0f, 0f) {

    private companion object {
        const val MAX_STACK = Notification.MAX_STACK
        const val DURATION_MS = Notification.DURATION_MS
        const val ENTER_MS = Notification.ENTER_MS

        const val SIZE_BOOST = 1.35f

        const val SCALE = 0.5f * SIZE_BOOST

        const val MARGIN_RIGHT = 34f
        const val MARGIN_BOTTOM = 84f

        const val CARD_H = 46f
        const val CARD_RADIUS = 11f
        const val CARD_GAP = 7f

        const val PAD_LEFT = 9f
        const val PAD_RIGHT = 12f
        const val ICON_SIZE = 24f
        const val ICON_RADIUS = 8f
        const val ICON_GAP = 8f
        const val ICON_FONT = 19
        const val ICON_CY = 23f

        const val TITLE_SIZE = 10
        const val CONTENT_SIZE = 13
        const val TITLE_FONT = 14
        const val CONTENT_FONT = 18

        const val TITLE_CY = 14f
        const val CONTENT_CY = 30f

        const val MIN_BODY_W = 101f
        const val MAX_BODY_W = 245f

        const val ACCENT_INSET = 9f
        const val BAR_INSET = 12f
        const val BAR_H = 2f

        const val BG_BLUR = 0xB8121928.toInt()
        const val BG_SOLID = 0xED141B2B.toInt()
        const val CARD_BORDER = 0x1AFFFFFF
        const val TITLE_COLOR = 0xFF8E9DBB.toInt()
        const val CONTENT_COLOR = 0xFFECF1FD.toInt()
        const val TRACK_COLOR = 0x13FFFFFF
    }

    private data class Tone(val main: Int, val soft: Int, val line: Int)

    private data class Card(
        val entry: Notification.Entry,
        val title: String,
        val content: String,
        val width: Float
    )

    private val flatUi = FlatUi()

    private val hud: HUD?
        get() = Oxygen.moduleManager.getModule(HUD::class.java) as? HUD

    private fun toneOf(type: NotificationType): Tone = when (type) {
        NotificationType.INFO -> Tone(0xFF7B98FF.toInt(), 0x267B98FF, 0x527B98FF)
        NotificationType.SUCCESS -> Tone(0xFF4CD08D.toInt(), 0x244CD08D, 0x4D4CD08D)
        NotificationType.WARN -> Tone(0xFFF3B14E.toInt(), 0x24F3B14E, 0x4DF3B14E)
        NotificationType.ERROR -> Tone(0xFFF46C6C.toInt(), 0x24F46C6C, 0x4DF46C6C)
    }

    private fun glyphOf(type: NotificationType): String = when (type) {
        NotificationType.INFO -> "\ue88e"
        NotificationType.SUCCESS -> "\ue86c"
        NotificationType.WARN -> "\ue002"
        NotificationType.ERROR -> "\ue000"
    }

    private fun fontFor(baseSize: Int) = Oxygen.fontmanager.font(
        max(1, (baseSize * SIZE_BOOST).roundToInt())
    )

    private fun textWidthV(baseSize: Int, text: String): Float {
        if (text.isEmpty()) return 0f
        return fontFor(baseSize).getStringWidth(text).toFloat() / SCALE
    }

    private fun fitTextV(baseSize: Int, text: String, maxWidth: Float): String {
        if (text.isEmpty() || maxWidth <= 0f) return ""
        if (textWidthV(baseSize, text) <= maxWidth) return text
        val font = fontFor(baseSize)
        val ellipse = "…"
        val ew = font.getStringWidth(ellipse) / SCALE
        if (ew >= maxWidth) return ellipse
        val sb = StringBuilder()
        var w = 0f
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val glyph = String(Character.toChars(cp))
            val gw = font.getStringWidth(glyph) / SCALE
            if (w + gw + ew > maxWidth) break
            sb.append(glyph)
            w += gw
            i += Character.charCount(cp)
        }
        return sb.append(ellipse).toString()
    }

    override fun render(sr: ScaledResolution): Boolean {
        if (!client.notification) {
            return placeholder(sr)
        }

        val now = System.currentTimeMillis()
        val entries = Notification.activeEntries(now)
        if (entries.isEmpty()) {
            return placeholder(sr)
        }

        val cards = ArrayList<Card>(entries.size)
        var stackW = 0f
        for (entry in entries) {
            val title = fitTextV(TITLE_SIZE, entry.title, MAX_BODY_W)
            val content = fitTextV(CONTENT_SIZE, entry.content, MAX_BODY_W)
            val titleW = textWidthV(TITLE_SIZE, title)
            val contentW = textWidthV(CONTENT_SIZE, content)
            val bodyW = max(titleW, contentW).coerceIn(MIN_BODY_W, MAX_BODY_W)
            val width = PAD_LEFT + ICON_SIZE + ICON_GAP + bodyW + PAD_RIGHT
            cards.add(Card(entry, title, content, width))
            stackW = max(stackW, width)
        }
        val stackH = cards.size * CARD_H + (cards.size - 1) * CARD_GAP

        val gw = stackW * SCALE
        val gh = stackH * SCALE
        setSize(gw, gh)
        if (!placed) {
            placeDefault(
                sr.scaledWidth - gw - MARGIN_RIGHT * SCALE,
                sr.scaledHeight - gh - MARGIN_BOTTOM * SCALE,
                sr
            )
        } else {
            updatePosition(sr)
        }

        val useBlur = (hud?.blur ?: true) && BlurEngine.isAvailable()
        val blurred = BooleanArray(cards.size)
        if (useBlur) {
            var gyOff = 0f
            for (i in cards.indices) {
                val card = cards[i]
                val fade = enterProgress(card.entry, now)
                val cardOffsetX = stackW - card.width + (1f - fade) * 22f
                val gx = x + cardOffsetX * SCALE
                val gy = y + (gyOff + (1f - fade) * 6f) * SCALE
                blurred[i] = BlurEngine.panel(gx, gy, card.width * SCALE, CARD_H * SCALE)
                    .round(CARD_RADIUS * SCALE)
                    .tint(scaleAlpha(BG_BLUR, fade))
                    .noGlow()
                    .draw()
                gyOff += CARD_H + CARD_GAP
            }
        }

        GlStateManager.pushMatrix()
        GlStateManager.translate(x, y, 0f)
        GlStateManager.scale(SCALE, SCALE, 1f)
        GlStateManager.disableDepth()
        try {
            var cardY = 0f
            for (i in cards.indices) {
                val card = cards[i]
                val fade = enterProgress(card.entry, now)
                val cardX = (stackW - card.width) + (1f - fade) * 22f
                drawCardShapes(card, cardX, cardY + (1f - fade) * 6f, blurred[i], fade, now)
                cardY += CARD_H + CARD_GAP
            }
        } finally {
            GlStateManager.color(1f, 1f, 1f, 1f)
            GlStateManager.enableDepth()
            GlStateManager.popMatrix()
        }

        val titleFont = fontFor(TITLE_SIZE)
        val contentFont = fontFor(CONTENT_SIZE)
        val iconFont = Oxygen.fontmanager.getFont("icons.ttf", ICON_FONT)
        val iconEm = ICON_FONT * 0.5f
        val titleTextOffset = titleFont.getHeight() * 0.51f
        val contentTextOffset = contentFont.getHeight() * 0.51f
        GlStateManager.enableBlend()
        try {
            var cardY = 0f
            for (i in cards.indices) {
                val card = cards[i]
                val fade = enterProgress(card.entry, now)
                val cardX = x + ((stackW - card.width) + (1f - fade) * 22f) * SCALE
                val cardTop = y + (cardY + (1f - fade) * 6f) * SCALE
                val tone = toneOf(card.entry.type)

                val glyph = glyphOf(card.entry.type)
                val iconCx = cardX + (PAD_LEFT + ICON_SIZE / 2f) * SCALE
                val iconCy = cardTop + ICON_CY * SCALE
                iconFont.drawString(
                    glyph,
                    iconCx - iconFont.getStringWidth(glyph) / 2f + 1f,
                    iconCy - 0.60f * iconEm,
                    scaleAlpha(tone.main, fade)
                )

                val bodyX = cardX + (PAD_LEFT + ICON_SIZE + ICON_GAP) * SCALE
                titleFont.drawString(
                    card.title, bodyX + 1f,
                    cardTop + TITLE_CY * SCALE - titleTextOffset,
                    scaleAlpha(TITLE_COLOR, fade)
                )
                contentFont.drawString(
                    card.content, bodyX + 1f,
                    cardTop + CONTENT_CY * SCALE - contentTextOffset,
                    scaleAlpha(CONTENT_COLOR, fade)
                )
                cardY += CARD_H + CARD_GAP
            }
        } finally {
            GlStateManager.color(1f, 1f, 1f, 1f)
        }
        return true
    }

    private fun placeholder(sr: ScaledResolution): Boolean {
        val gw = 190f * SCALE
        val gh = CARD_H * SCALE
        setSize(gw, gh)
        if (!placed) {
            placeDefault(
                sr.scaledWidth - gw - MARGIN_RIGHT * SCALE,
                sr.scaledHeight - gh - MARGIN_BOTTOM * SCALE,
                sr
            )
        }
        return false
    }

    private fun enterProgress(entry: Notification.Entry, now: Long): Float {
        val k = ((now - entry.createdAt) / ENTER_MS.toFloat()).coerceIn(0f, 1f)
        return 1f - (1f - k).pow(3)
    }

    private fun drawCardShapes(
        card: Card,
        cardX: Float,
        cardY: Float,
        blurred: Boolean,
        fade: Float,
        now: Long
    ) {
        val ui = flatUi
        val tone = toneOf(card.entry.type)
        val a = fade

        if (!blurred) {
            ui.drawSoftShadow(
                cardX, cardY, card.width, CARD_H, CARD_RADIUS,
                0x000000, 0.28f * a, 3f, 4f, 5
            )
            ui.drawRoundedRect(cardX, cardY, card.width, CARD_H, CARD_RADIUS, scaleAlpha(BG_SOLID, a))
        }
        ui.drawRoundedOutline(cardX, cardY, card.width, CARD_H, CARD_RADIUS, scaleAlpha(CARD_BORDER, a), 1f)

        ui.drawRoundedRect(
            cardX, cardY + ACCENT_INSET, 2f, CARD_H - ACCENT_INSET * 2f, 1f,
            scaleAlpha(tone.main, 0.85f * a)
        )

        val iconX = cardX + PAD_LEFT
        val iconY = cardY + ICON_CY - ICON_SIZE / 2f
        ui.drawRoundedRect(iconX, iconY, ICON_SIZE, ICON_SIZE, ICON_RADIUS, scaleAlpha(tone.soft, a))
        ui.drawRoundedOutline(iconX, iconY, ICON_SIZE, ICON_SIZE, ICON_RADIUS, scaleAlpha(tone.line, a), 1f)

        val elapsed = (now - card.entry.createdAt).coerceIn(0L, DURATION_MS)
        val remain = 1f - elapsed.toFloat() / DURATION_MS.toFloat()
        val barX = cardX + BAR_INSET
        val barW = card.width - BAR_INSET * 2f
        val barY = cardY + CARD_H - BAR_H
        ui.drawRoundedRect(barX, barY, barW, BAR_H, 1f, scaleAlpha(TRACK_COLOR, a))
        val fillW = barW * remain.coerceIn(0f, 1f)
        if (fillW > 0.05f) {
            ui.drawRoundedRect(barX, barY, fillW, BAR_H, 1f, scaleAlpha(tone.main, a))
        }
    }
}
