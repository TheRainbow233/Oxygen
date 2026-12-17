package org.oxygen.gui.hud

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.flat.FlatUi
import org.oxygen.module.modules.render.Scoreboard
import org.oxygen.utils.render.BlurEngine
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.scoreboard.ScorePlayerTeam
import kotlin.math.max
import kotlin.math.roundToInt

class ScoreboardHudElement(private val module: Scoreboard) : HudElement("scoreboard", "Scoreboard", 0f, 0f) {

    private companion object {
        const val TITLE_FONT_SIZE = 22
        const val ENTRY_FONT_SIZE = 18

        const val PADDING_X = 10f
        const val PADDING_Y = 8f
        const val HEADER_GAP = 15f
        const val ENTRY_GAP = 2f
        const val SCORE_GAP = 8f

        const val HEADER_OVERLAY = 0x32000000
        const val SCORE_COLOR = 0xE6FF5555.toInt()
    }

    private data class Row(
        val name: String,
        val score: String,
        val nameWidth: Float,
        val scoreWidth: Float
    )

    private data class Frame(
        val scale: Float,
        val width: Float,
        val height: Float,
        val headerHeight: Float,
        val title: String,
        val titleWidth: Float,
        val titleHeight: Float,
        val titleFontSize: Int,
        val entryFontSize: Int,
        val rows: List<Row>,
        val entryHeight: Float
    )

    private val flatUi = FlatUi()

    override fun render(sr: ScaledResolution): Boolean {
        if (!module.toggle) {
            return placeholder(sr)
        }
        val frame = buildFrame() ?: return placeholder(sr)

        val w = frame.width
        val h = frame.height
        setSize(w, h)
        if (!placed) {
            placeDefault(sr.scaledWidth - w - 6f, (sr.scaledHeight - h) / 2f, sr)
        }

        drawPanel(sr, frame, w, h)
        drawTexts(frame)
        return true
    }

    private fun placeholder(sr: ScaledResolution): Boolean {
        val s = module.scale.toFloat().coerceIn(0.5f, 2f)
        val w = 140f * s
        val h = 80f * s
        setSize(w, h)
        if (!placed) {
            placeDefault(sr.scaledWidth - w - 6f, (sr.scaledHeight - h) / 2f, sr)
        }
        return false
    }

    private fun buildFrame(): Frame? {
        val world = MinecraftWrapper.world ?: return null
        val scoreboard = world.scoreboard ?: return null
        val objective = scoreboard.getObjectiveInDisplaySlot(1) ?: return null

        val title = module.replaceText(objective.displayName ?: "")
        val entries = scoreboard.getSortedScores(objective)
            .filter { it.playerName != null && !it.playerName.startsWith("#") }
            .sortedByDescending { it.scorePoints }
            .take(15)
        if (entries.isEmpty()) return null

        val s = module.scale.toFloat().coerceIn(0.5f, 2f)
        val titleSize = (TITLE_FONT_SIZE * s).roundToInt().coerceAtLeast(1)
        val entrySize = (ENTRY_FONT_SIZE * s).roundToInt().coerceAtLeast(1)
        val titleFont = Oxygen.fontmanager.font(titleSize)
        val entryFont = Oxygen.fontmanager.font(entrySize)

        val padX = PADDING_X * s
        val padY = PADDING_Y * s
        val headerGap = HEADER_GAP * s
        val entryGap = ENTRY_GAP * s
        val scoreGap = SCORE_GAP * s

        val titleWidth = titleFont.getStringWidth(title).toFloat()
        val titleHeight = titleFont.getHeight().toFloat()

        val rows = entries.map { score ->
            val name = score.playerName
            val team = scoreboard.getPlayersTeam(name)
            val formatted = module.replaceText(ScorePlayerTeam.formatPlayerName(team, name) ?: name)
            val scoreText = score.scorePoints.toString()
            Row(
                formatted,
                scoreText,
                entryFont.getStringWidth(formatted).toFloat(),
                entryFont.getStringWidth(scoreText).toFloat()
            )
        }

        var maxWidth = titleWidth
        for (row in rows) {
            maxWidth = max(maxWidth, row.nameWidth + row.scoreWidth + scoreGap)
        }
        val entryHeight = entryFont.getHeight().toFloat()
        val totalWidth = maxWidth + padX * 2f
        val totalHeight = padY * 2f + titleHeight + headerGap +
                rows.size * (entryHeight + entryGap) - entryGap

        return Frame(
            scale = s,
            width = totalWidth,
            height = totalHeight,
            headerHeight = titleHeight + padY * 2f,
            title = title,
            titleWidth = titleWidth,
            titleHeight = titleHeight,
            titleFontSize = titleSize,
            entryFontSize = entrySize,
            rows = rows,
            entryHeight = entryHeight
        )
    }

    private fun drawPanel(sr: ScaledResolution, frame: Frame, w: Float, h: Float) {
        val s = frame.scale
        val radius = module.cornerRadius.toFloat() * s
        var blurred = false

        if (module.backgroundBlur && BlurEngine.isAvailable()) {
            val panel = BlurEngine.panel(x, y, w, h)
                .round(radius)
                .tint(module.backgroundColor)
            if (module.dropShadow) {
                val sc = module.shadowColor
                val opacity = (((sc ushr 24) and 0xFF) / 255f).coerceIn(0f, 1f)
                panel.glow(sc and 0xFFFFFF, module.shadowBlur.toFloat() * s, opacity)
            } else {
                panel.noGlow()
            }
            val prevStrength = BlurEngine.strength
            BlurEngine.strength = (module.blurStrength / 15.0).toFloat().coerceIn(0f, 1f)
            try {
                blurred = panel.draw()
            } finally {
                BlurEngine.strength = prevStrength
            }
        }

        drawFlatRounded(sr, frame, w, h, radius, headerOnly = blurred)
    }

    private fun drawFlatRounded(
        sr: ScaledResolution,
        frame: Frame,
        w: Float,
        h: Float,
        radius: Float,
        headerOnly: Boolean
    ) {
        val ui = flatUi
        ui.update(sr)
        val sc = ui.scale
        if (sc <= 0f) return

        val vx = ui.toVirtualX(x)
        val vy = ui.toVirtualY(y)
        val vw = w / sc
        val vh = h / sc
        val vr = radius / sc

        GlStateManager.pushMatrix()
        GlStateManager.translate(ui.originX, ui.originY, 0f)
        GlStateManager.scale(sc, sc, 1f)
        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        try {
            if (!headerOnly) {
                if (module.dropShadow) {
                    val scColor = module.shadowColor
                    val rgb = scColor and 0xFFFFFF
                    val alpha = (((scColor ushr 24) and 0xFF) / 255f).coerceIn(0f, 1f)
                    val blurPx = module.shadowBlur.toFloat() * frame.scale
                    val stepV = blurPx / (8f * sc)
                    ui.drawSoftShadow(
                        vx, vy, vw, vh, vr, rgb,
                        (alpha * 0.8f).coerceIn(0f, 1f), 0f, stepV, 8
                    )
                }
                ui.drawRoundedRect(vx, vy, vw, vh, vr, module.backgroundColor)
            }
            val headerH = frame.headerHeight
            if (headerH > 0f) {
                ui.drawRoundedRect(vx, vy, vw, headerH / sc, vr, HEADER_OVERLAY)
            }
        } finally {
            ui.clearScissor()
            GlStateManager.color(1f, 1f, 1f, 1f)
            GlStateManager.enableDepth()
            GlStateManager.popMatrix()
        }
    }

    private fun drawTexts(frame: Frame) {
        val titleFont = Oxygen.fontmanager.font(frame.titleFontSize)
        val entryFont = Oxygen.fontmanager.font(frame.entryFontSize)
        val s = frame.scale
        val padX = PADDING_X * s
        val padY = PADDING_Y * s
        val headerGap = HEADER_GAP * s
        val entryGap = ENTRY_GAP * s

        GlStateManager.pushMatrix()
        try {
            GlStateManager.translate(x, y, 0f)

            val titleX = (frame.width - frame.titleWidth) / 2f
            titleFont.drawString(frame.title, titleX, padY, 0xFFFFFFFF.toInt())

            var rowY = padY + frame.titleHeight + headerGap
            for (row in frame.rows) {
                entryFont.drawString(row.name, padX, rowY, 0xFFFFFFFF.toInt())
                entryFont.drawString(
                    row.score,
                    frame.width - padX - row.scoreWidth,
                    rowY,
                    SCORE_COLOR
                )
                rowY += frame.entryHeight + entryGap
            }
        } finally {
            GlStateManager.popMatrix()
            GlStateManager.color(1f, 1f, 1f, 1f)
        }
    }
}
