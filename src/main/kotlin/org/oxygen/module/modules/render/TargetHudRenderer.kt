package org.oxygen.module.modules.render

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.Oxygen
import org.oxygen.module.modules.client.HUD
import org.oxygen.module.modules.combat.KillAura
import org.oxygen.utils.render.BlurEngine
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.entity.EntityLivingBase
import net.minecraft.util.ResourceLocation
import net.minecraft.util.Vec3
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.util.glu.GLU
import java.awt.Color
import java.util.Locale
import java.util.Random
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class TargetHudRenderer(private val module: TargetHUD) {

    companion object {
        private const val PAD_L = 6f
        private const val PAD_R = 7f
        private const val AVATAR = 30f
        private const val AVATAR_RADIUS = 10f
        private const val AVATAR_Y = 6f
        private const val AVATAR_CENTER = PAD_L + AVATAR / 2f
        private const val GAP = 7f
        private const val CONTENT_X = PAD_L + AVATAR + GAP
        private const val CONTENT_MIN = 68f
        private const val CONTENT_MAX = 112f
        private const val HEIGHT = 42f
        private const val RADIUS = 13f
        private const val BAR_H = 5f
        private const val BAR_GAP = 3f
        private const val HP_GAP = 1f
        private const val BODY_GAP = 6f
        private const val EDGE = 8f
        private const val MIN_CARD_WIDTH = PAD_L + AVATAR + GAP + CONTENT_MIN + PAD_R
        private const val BLUR_COVERAGE = 0.68f
        private const val OFF_SCREEN_MARGIN = 28f
        private const val SWITCH_HOLD_MS = 160L
        private const val HIT_SHRINK = 0.16f
        private const val BURST_PER_HIT = 6.9f
        private const val FONT_NAME = 13
        private const val FONT_HP = 10
        private const val FONT_HP_SUFFIX = 7
        private const val HP_SUFFIX_GAP = 2f
        private const val ALIGN_LEFT = 0
        private const val ALIGN_CENTER = 1
        private const val ALIGN_RIGHT = 2

        private val PRIMARY = Color(255, 255, 255)
        private val SECONDARY_CONTAINER = Color(25, 25, 25)
        private val ON_SECONDARY_CONTAINER = Color(0xE9, 0xDD, 0xFF)
        private val TERTIARY = Color(0xE2, 0x9B, 0xB2)
        private val ERROR = Color(0xFF, 0xB3, 0xAA)
        private val ON_SURFACE = Color(0xE6, 0xE1, 0xE7)
        private val HP_SUFFIX = Color(0xB7, 0xB1, 0xC2)
        private val SURFACE_CONTAINER_HIGH = Color(0x25, 0x22, 0x29)
        private val SURFACE_CONTAINER_HIGHEST = Color(0x2E, 0x2B, 0x32)

        private val HIT_RED = Color(0xFF, 0x4B, 0x4B)
    }

    private val mc: net.minecraft.client.Minecraft by lazy { net.minecraft.client.Minecraft.getMinecraft() }

    private fun isHudBlurOn(): Boolean =
        (Oxygen.moduleManager.getModule("HUD") as? HUD)?.blur ?: true

    private val visAnim = Anim(0f)
    private val widthAnim = Anim(MIN_CARD_WIDTH)
    private val contentAnim = Anim(1f)
    private val healthFillAnim = Anim(0f)
    private val healthLagAnim = Anim(0f)
    private val lowHealthAnim = Anim(0f)
    private val particles = TargetHudParticles()
    private val random = Random()

    private var hitPulse = 0f
    private var hitVisual = 0f
    private var lastHurtTime = 0

    private var entity: EntityLivingBase? = null
    private var lostAt = 0L
    private var switchedAt = 0L

    private var cachedName = ""
    private var health = 0f
    private var maxHealth = 20f
    private var absorption = 0f
    private var cachedSkin: ResourceLocation? = null
    private var isPlayerTarget = false

    private var cardX = 0f
    private var cardY = 0f
    private var cardPlaced = false
    private var lastFrameNanos = 0L

    private val modelViewBuf = BufferUtils.createFloatBuffer(16)
    private val projectionBuf = BufferUtils.createFloatBuffer(16)
    private val viewportBuf = BufferUtils.createIntBuffer(16)
    private val screenBuf = BufferUtils.createFloatBuffer(3)
    private val edgeBuf = BufferUtils.createFloatBuffer(3)
    private var projX = 0f
    private var projY = 0f
    private var projHalfWidth = 0f
    private var hasProj = false

    private fun updateProjection(target: EntityLivingBase?, partialTicks: Float) {
        if (target == null) {
            hasProj = false
            projHalfWidth = 0f
            return
        }
        val pt = partialTicks.toDouble()
        val rm = mc.renderManager
        val px = target.lastTickPosX + (target.posX - target.lastTickPosX) * pt
        val py = target.lastTickPosY + (target.posY - target.lastTickPosY) * pt + target.height.toDouble() * 0.5
        val pz = target.lastTickPosZ + (target.posZ - target.lastTickPosZ) * pt

        var rightX = 0.0
        var rightZ = 0.0
        val view = mc.renderViewEntity
        if (view != null) {
            val look = view.getLook(partialTicks)
            val dot = look.dotProduct(Vec3(px - rm.viewerPosX, py - rm.viewerPosY, pz - rm.viewerPosZ))
            if (dot <= 0.1) {
                hasProj = false
                projHalfWidth = 0f
                return
            }
            val horizontal = Math.sqrt(look.xCoord * look.xCoord + look.zCoord * look.zCoord)
            if (horizontal > 1.0E-4) {
                rightX = -look.zCoord / horizontal
                rightZ = look.xCoord / horizontal
            }
        }
        val halfWorld = target.width * 0.5
        val ex = px + rightX * halfWorld
        val ez = pz + rightZ * halfWorld

        modelViewBuf.clear()
        projectionBuf.clear()
        viewportBuf.clear()
        screenBuf.clear()
        edgeBuf.clear()

        val prevMatrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE)
        GL11.glMatrixMode(GL11.GL_PROJECTION)
        GL11.glPushMatrix()
        GL11.glMatrixMode(GL11.GL_MODELVIEW)
        GL11.glPushMatrix()
        val ok: Boolean
        val okEdge: Boolean
        try {
            GL11.glLoadIdentity()
            mc.entityRenderer.setupCameraTransform(partialTicks, 0)
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, modelViewBuf)
            modelViewBuf.rewind()
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projectionBuf)
            projectionBuf.rewind()
            GL11.glGetInteger(GL11.GL_VIEWPORT, viewportBuf)
            viewportBuf.rewind()
            ok = GLU.gluProject(
                (px - rm.viewerPosX).toFloat(),
                (py - rm.viewerPosY).toFloat(),
                (pz - rm.viewerPosZ).toFloat(),
                modelViewBuf, projectionBuf, viewportBuf, screenBuf
            )
            modelViewBuf.rewind()
            projectionBuf.rewind()
            viewportBuf.rewind()
            okEdge = GLU.gluProject(
                (ex - rm.viewerPosX).toFloat(),
                (py - rm.viewerPosY).toFloat(),
                (ez - rm.viewerPosZ).toFloat(),
                modelViewBuf, projectionBuf, viewportBuf, edgeBuf
            )
        } finally {
            GL11.glMatrixMode(GL11.GL_PROJECTION)
            GL11.glPopMatrix()
            GL11.glMatrixMode(GL11.GL_MODELVIEW)
            GL11.glPopMatrix()
            GL11.glMatrixMode(prevMatrixMode)
        }
        if (!ok) {
            hasProj = false
            projHalfWidth = 0f
            return
        }
        val depth = screenBuf.get(2)
        if (depth !in 0f..1f) {
            hasProj = false
            projHalfWidth = 0f
            return
        }
        val sr = ScaledResolution(mc)
        val scale = sr.scaleFactor.toFloat()
        val sx = screenBuf.get(0) / scale
        val sy = (mc.displayHeight - screenBuf.get(1)) / scale
        if (sx < -OFF_SCREEN_MARGIN || sx > sr.scaledWidth + OFF_SCREEN_MARGIN
            || sy < -OFF_SCREEN_MARGIN || sy > sr.scaledHeight + OFF_SCREEN_MARGIN
        ) {
            hasProj = false
            projHalfWidth = 0f
            return
        }
        var halfW = 0f
        if (okEdge && edgeBuf.get(2) in 0f..1f) {
            halfW = Math.abs(edgeBuf.get(0) / scale - sx).toFloat()
        }
        projX = sx
        projY = sy
        projHalfWidth = halfW
        hasProj = true
    }

    fun render(sr: ScaledResolution) {
        if (!MinecraftWrapper.isInGame) {
            return
        }
        val now = System.currentTimeMillis()
        val delta = tick()
        val partialTicks = mc.timer.renderPartialTicks
        val scale = module.scale.toFloat().coerceIn(0.4f, 2.5f)

        val target = resolveTarget()
        if (module.hitParticles) particles.update(delta) else particles.clear()
        updateTarget(target, now, delta, partialTicks)
        updateProjection(target, partialTicks)

        val active = entity != null && (lostAt != 0L || (target != null && hasProj))
        visAnim.to(
            if (active) 1f else 0f,
            if (active) 180f else 200f,
            if (active) Ease.EMPHASIZED else Ease.EMPHASIZED_ACCELERATE
        )
        visAnim.update(delta)
        val fade = visAnim.value()
        if (fade <= 0.002f) {
            particles.clear()
            clearContent()
            return
        }

        val targetWidth = cardWidth()
        widthAnim.to(targetWidth, 200f, Ease.EMPHASIZED_DECELERATE)
        widthAnim.update(delta)
        val layoutWidth = widthAnim.value()
        val cardW = layoutWidth * scale
        val cardH = HEIGHT * scale

        updateCardPosition(sr, now, delta, cardW, cardH)

        var bgDrawn = false
        if (isHudBlurOn() && module.frosted && fade > 0.995f && BlurEngine.isAvailable()) {
            bgDrawn = BlurEngine.panel(cardX, cardY, cardW, cardH)
                .round(RADIUS * scale)
                .tint(withAlpha(SURFACE_CONTAINER_HIGH, BLUR_COVERAGE))
                .draw()
        }
        if (!bgDrawn) {
            drawRoundedRect(
                cardX, cardY, cardW, cardH, RADIUS * scale,
                scaleAlpha(withAlpha(SURFACE_CONTAINER_HIGH, 0.93f), fade)
            )
        }

        if (fade > 0.002f) {
            val lowFactor = lowHealthAnim.value().coerceIn(0f, 1f)
            val pulse = 0.55f + 0.45f * (0.5f + 0.5f * sin((now % 1600L) / 1600.0 * Math.PI * 2.0).toFloat())
            val borderEmphasis = max(hitVisual.coerceIn(0f, 1f), lowFactor * pulse).coerceIn(0f, 1f)
            val borderColor = scaleAlpha(
                mixSrgb(Color.WHITE, HIT_RED, borderEmphasis),
                (0.10f + 0.26f * borderEmphasis) * fade
            )
            drawRoundedOutline(cardX, cardY, cardW, cardH, RADIUS * scale, max(1f, scale), borderColor)
        }

        val centerX = cardX + cardW / 2f
        val centerY = cardY + cardH / 2f
        val contentAlpha = fade * contentAnim.value()
        GlStateManager.pushMatrix()
        try {
            GlStateManager.translate(centerX, centerY, 0f)
            val s = scale * (0.96f + 0.04f * fade)
            GlStateManager.scale(s, s, 1f)
            GlStateManager.translate(-layoutWidth / 2f, -HEIGHT / 2f, 0f)
            drawCard(layoutWidth, contentAlpha)
        } finally {
            GlStateManager.popMatrix()
        }
    }

    private fun resolveTarget(): EntityLivingBase? {
        val player = MinecraftWrapper.player ?: return null
        val killAura = Oxygen.moduleManager.getModule("KillAura")
        if (killAura != null && !killAura.toggle) {
            return null
        }
        val target = KillAura.target ?: return null
        if (target === player || target.isDead || target.worldObj !== mc.theWorld) {
            return null
        }
        return target
    }

    private fun updateTarget(
        target: EntityLivingBase?,
        now: Long,
        delta: Float,
        partialTicks: Float
    ) {
        if (target != null) {
            if (target !== entity) {
                val switching = entity != null
                entity = target
                switchedAt = now
                contentAnim.set(if (switching) 0.2f else 0.55f)
                contentAnim.to(1f, if (switching) 180f else 220f, Ease.DECELERATE)
                healthFillAnim.set(healthRatio(target))
                healthLagAnim.set(healthRatio(target))
                resetHit()
                if (!switching) {
                    cardPlaced = false
                }
            }
            lostAt = 0L
            refresh(target)
            trackHit(target, partialTicks)
        } else if (entity != null) {
            hitPulse = 0f
            if (lostAt == 0L) {
                lostAt = now
            }
            if (now - lostAt >= (module.linger.toFloat() * 1000f).toLong()) {
                entity = null
            }
        }
        val blend = 1f - exp(-delta / 38f)
        hitVisual += (hitPulse - hitVisual) * blend
        if (hitVisual < 0.002f) {
            hitVisual = 0f
        }
        contentAnim.update(delta)
        healthFillAnim.update(delta)
        healthLagAnim.update(delta)
        lowHealthAnim.to(if (healthRatio() <= 0.3f) 1f else 0f, 250f, Ease.DECELERATE)
        lowHealthAnim.update(delta)
    }

    private fun refresh(target: EntityLivingBase) {
        cachedName = target.displayName.unformattedText
        health = target.health
        maxHealth = max(target.maxHealth, 1f)
        absorption = max(target.absorptionAmount, 0f)
        val clientPlayer = target as? AbstractClientPlayer
        isPlayerTarget = clientPlayer != null
        cachedSkin = clientPlayer?.locationSkin
        healthFillAnim.to(healthRatio(), 250f, Ease.DECELERATE)
        healthLagAnim.to(healthRatio(), 650f, Ease.DECELERATE)
    }

    private fun trackHit(target: EntityLivingBase, partialTicks: Float) {
        val hurtTime = target.hurtTime
        val hurt = ((hurtTime - partialTicks) / 10f).coerceIn(0f, 1f)
        hitPulse = if (module.hitAnimation) hurt else 0f

        val freshHit = hurtTime > lastHurtTime
        lastHurtTime = hurtTime
        if (!module.hitParticles || !freshHit) {
            return
        }
        val accent = PRIMARY.rgb
        val accentAlt = TERTIARY.rgb
        val wanted = BURST_PER_HIT * module.particleAmount.toFloat()
        var count = wanted.toInt()
        if (random.nextFloat() < wanted - count) {
            count++
        }
        particles.burst(AVATAR_CENTER, AVATAR_CENTER, count, module.burstForce.toFloat(), accent, accentAlt)
    }

    private fun resetHit() {
        hitPulse = 0f
        hitVisual = 0f
        lastHurtTime = 0
        particles.clear()
    }

    private fun healthRatio(target: EntityLivingBase): Float =
        (target.health / max(target.maxHealth, 1f)).coerceIn(0f, 1f)

    private fun healthRatio(): Float = (health / max(maxHealth, 1f)).coerceIn(0f, 1f)

    private fun healthValueText(): String = String.format(Locale.ROOT, "%.1f", health)

    private fun healthTextWidth(): Float {
        if (!module.showHealth) return 0f
        val valueWidth = Oxygen.fontmanager.font(FONT_HP).getStringWidth(healthValueText()).toFloat()
        val suffixWidth = Oxygen.fontmanager.font(FONT_HP_SUFFIX).getStringWidth("HP").toFloat()
        return valueWidth + HP_SUFFIX_GAP + suffixWidth
    }

    private fun contentWidth(): Float {
        val nameWidth = Oxygen.fontmanager.font(FONT_NAME).getStringWidth(cachedName).toFloat()
        return max(nameWidth, healthTextWidth()).coerceIn(CONTENT_MIN, CONTENT_MAX)
    }

    private fun cardWidth(): Float = PAD_L + AVATAR + GAP + contentWidth() + PAD_R

    private fun updateCardPosition(
        sr: ScaledResolution,
        now: Long,
        delta: Float,
        cardW: Float,
        cardH: Float
    ) {
        val screenW = sr.scaledWidth.toFloat()
        val screenH = sr.scaledHeight.toFloat()
        val uiScale = cardH / HEIGHT
        val edge = EDGE * uiScale
        val follow = entity != null && lostAt == 0L && hasProj
        val leftSide = module.side.equals("Left", ignoreCase = true)

        var desiredX = cardX
        var desiredY = cardY
        if (follow) {
            val offset = projHalfWidth + BODY_GAP * uiScale
            val rawX = if (leftSide) projX - offset - cardW else projX + offset
            desiredX = rawX.coerceIn(edge, max(edge, screenW - cardW - edge))
            desiredY = (projY - cardH / 2f).coerceIn(edge, max(edge, screenH - cardH - edge))
        }

        val lingering = lostAt != 0L
        val switching = now - switchedAt < SWITCH_HOLD_MS
        val hidden = entity == null

        if (!cardPlaced) {
            if (follow) {
                cardX = desiredX
                cardY = desiredY
            }
            cardPlaced = true
        } else if (hidden || lingering || switching || !follow) {
        } else {
            val blend = 1f - exp(-delta / 70f)
            cardX += (desiredX - cardX) * blend
            cardY += (desiredY - cardY) * blend
        }
    }

    private fun drawCard(layoutWidth: Float, alpha: Float) {
        drawAvatar(alpha)

        val contentX = CONTENT_X
        val contentW = max(1f, layoutWidth - contentX - PAD_R)
        val low = lowHealthAnim.value().coerceIn(0f, 1f)
        val nameFont = Oxygen.fontmanager.font(FONT_NAME)
        val nameH = nameFont.getHeight().toFloat()
        val hpFont = Oxygen.fontmanager.font(FONT_HP)
        val hpH = hpFont.getHeight().toFloat()
        val hpVisible = module.showHealth
        val hpBlock = if (hpVisible) HP_GAP + hpH else 0f
        val blockH = nameH + hpBlock + BAR_GAP + BAR_H
        val top = (HEIGHT - blockH) / 2f
        val nameCenterY = top + nameH / 2f
        val hpCenterY = top + nameH + HP_GAP + hpH / 2f
        val barY = top + nameH + hpBlock + BAR_GAP

        val label = truncateText(FONT_NAME, cachedName, contentW)
        drawText(FONT_NAME, label, contentX, nameCenterY, scaleAlpha(ON_SURFACE, alpha), ALIGN_LEFT)

        if (hpVisible) {
            val hpText = healthValueText()
            val valueWidth = hpFont.getStringWidth(hpText).toFloat()
            val suffixFont = Oxygen.fontmanager.font(FONT_HP_SUFFIX)
            val suffixCenterY = hpCenterY + (hpFont.getHeight() - suffixFont.getHeight()) / 2f
            drawText(FONT_HP, hpText, contentX, hpCenterY, scaleAlpha(mixSrgb(PRIMARY, ERROR, low), alpha), ALIGN_LEFT)
            drawText(
                FONT_HP_SUFFIX, "HP", contentX + valueWidth + HP_SUFFIX_GAP, suffixCenterY,
                scaleAlpha(mixSrgb(HP_SUFFIX, ERROR, low), alpha), ALIGN_LEFT
            )
        }

        drawHealthBar(contentX, barY, contentW, alpha)
        particles.render(alpha)
    }

    private fun drawAvatar(alpha: Float) {
        if (!isPlayerTarget) {
            return
        }
        val hit = hitVisual.coerceIn(0f, 1f)
        val squash = 1f - HIT_SHRINK * hit
        val pushed = squash < 0.999f
        if (pushed) {
            GlStateManager.pushMatrix()
            GlStateManager.translate(AVATAR_CENTER, AVATAR_CENTER, 0f)
            GlStateManager.scale(squash, squash, 1f)
            GlStateManager.translate(-AVATAR_CENTER, -AVATAR_CENTER, 0f)
        }
        try {
            drawRoundedRect(
                PAD_L, AVATAR_Y, AVATAR, AVATAR, AVATAR_RADIUS,
                scaleAlpha(SECONDARY_CONTAINER, alpha)
            )
            val skin = cachedSkin
            if (skin != null) {
                val tint = if (hit > 0.01f) {
                    Color(mixSrgb(Color.WHITE, HIT_RED, hit * 0.85f), true)
                } else {
                    Color.WHITE
                }
                drawTextureSubrect(
                    skin, PAD_L + 2f, AVATAR_Y + 2f, AVATAR - 4f, AVATAR - 4f,
                    8f / 64f, 8f / 64f, 16f / 64f, 16f / 64f,
                    scaleAlpha(tint, alpha), nearest = true
                )
            } else {
                val letter = if (cachedName.isEmpty()) "?" else cachedName.substring(0, 1).uppercase(Locale.ROOT)
                val base = if (hit > 0.01f) {
                    Color(mixSrgb(ON_SECONDARY_CONTAINER, HIT_RED, hit * 0.85f), true)
                } else {
                    ON_SECONDARY_CONTAINER
                }
                drawText(FONT_NAME, letter, AVATAR_CENTER, AVATAR_CENTER, scaleAlpha(base, alpha), ALIGN_CENTER)
            }
            if (hit > 0.01f) {
                TargetHudParticles.halo(
                    AVATAR_CENTER, AVATAR_CENTER, AVATAR * 0.5f,
                    ERROR.rgb, 0.20f * hit * alpha
                )
            }
        } finally {
            if (pushed) {
                GlStateManager.popMatrix()
            }
        }
    }

    private fun drawHealthBar(barX: Float, barY: Float, barWidth: Float, alpha: Float) {
        val fill = healthFillAnim.value().coerceIn(0f, 1f)
        val lag = healthLagAnim.value().coerceIn(0f, 1f)
        val low = lowHealthAnim.value().coerceIn(0f, 1f)
        val fillColor = mixSrgb(PRIMARY, ERROR, low)
        val track = mixLinear(SURFACE_CONTAINER_HIGH, SURFACE_CONTAINER_HIGHEST, 0.9f)

        drawRoundedRect(barX, barY, barWidth, BAR_H, BAR_H / 2f, scaleAlpha(track, alpha))

        if (lag > fill + 0.002f) {
            drawRoundedRect(
                barX, barY, barWidth * lag, BAR_H, BAR_H / 2f,
                scaleAlpha(withAlpha(ERROR, 0.55f), alpha)
            )
        }
        if (fill > 0.002f) {
            drawRoundedRect(
                barX, barY, barWidth * fill, BAR_H, BAR_H / 2f,
                scaleAlpha(fillColor, alpha)
            )
        }
        val absorb = (absorption / maxHealth).coerceIn(0f, 1f - fill)
        if (absorb > 0.002f) {
            drawRoundedRect(
                barX + barWidth * fill, barY, barWidth * absorb, BAR_H, BAR_H / 2f,
                scaleAlpha(TERTIARY, alpha)
            )
        }
    }

    private fun drawText(size: Int, text: String, x: Float, yCenter: Float, color: Int, align: Int) {
        if (text.isEmpty() || ((color ushr 24) and 0xFF) <= 0) {
            return
        }
        val font = Oxygen.fontmanager.font(size)
        val w = font.getStringWidth(text).toFloat()
        val tx = when (align) {
            ALIGN_CENTER -> x - w / 2f
            ALIGN_RIGHT -> x - w
            else -> x
        }
        font.drawString(text, tx, yCenter - font.getHeight() / 2f, color)
    }

    private fun truncateText(size: Int, text: String, maxWidth: Float): String {
        if (text.isEmpty()) {
            return text
        }
        val font = Oxygen.fontmanager.font(size)
        if (font.getStringWidth(text) <= maxWidth + 0.05f) {
            return text
        }
        val ellipsis = "..."
        val budget = maxWidth - font.getStringWidth(ellipsis)
        var low = 0
        var high = text.length
        while (low < high) {
            val mid = (low + high + 1) / 2
            if (font.getStringWidth(text.substring(0, mid)) <= budget) {
                low = mid
            } else {
                high = mid - 1
            }
        }
        return text.substring(0, low) + ellipsis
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
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        val hadCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.disableTexture2D()
        GlStateManager.disableCull()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        val cr = ((color shr 16) and 0xFF) / 255f
        val cg = ((color shr 8) and 0xFF) / 255f
        val cb = (color and 0xFF) / 255f
        setColor(cr, cg, cb, a)
        try {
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
        } finally {
            resetColor()
            restoreTexture(hadTexture)
            if (hadCull) GlStateManager.enableCull() else GlStateManager.disableCull()
        }
    }

    private fun drawRoundedOutline(
        x: Float, y: Float, w: Float, h: Float, radius: Float, thickness: Float, color: Int
    ) {
        if (w <= 0f || h <= 0f || thickness <= 0f) {
            return
        }
        val a = ((color ushr 24) and 0xFF) / 255f
        if (a <= 0.001f) {
            return
        }
        val r = min(radius, min(w, h) / 2f).coerceAtLeast(0f)
        val innerR = max(0f, r - thickness)
        val outer = roundedRectPoints(x, y, w, h, r)
        val inner = roundedRectPoints(x + thickness, y + thickness, w - thickness * 2f, h - thickness * 2f, innerR)
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        val hadCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        GlStateManager.disableTexture2D()
        GlStateManager.disableCull()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        setColor(((color shr 16) and 0xFF) / 255f, ((color shr 8) and 0xFF) / 255f, (color and 0xFF) / 255f, a)
        try {
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
            for (i in 0..outer.size) {
                val idx = i % outer.size
                GL11.glVertex2f(outer[idx].first, outer[idx].second)
                GL11.glVertex2f(inner[idx].first, inner[idx].second)
            }
            GL11.glEnd()
        } finally {
            resetColor()
            restoreTexture(hadTexture)
            if (hadCull) GlStateManager.enableCull() else GlStateManager.disableCull()
        }
    }

    private fun roundedRectPoints(x: Float, y: Float, w: Float, h: Float, radius: Float): List<Pair<Float, Float>> {
        val r = min(radius, min(w, h) / 2f).coerceAtLeast(0f)
        val points = ArrayList<Pair<Float, Float>>(24)
        val steps = 5
        fun arc(cx: Float, cy: Float, startDeg: Double, endDeg: Double) {
            for (i in 0..steps) {
                val angle = Math.toRadians(startDeg + (endDeg - startDeg) * i / steps)
                points.add(
                    (cx + cos(angle).toFloat() * r) to (cy + sin(angle).toFloat() * r)
                )
            }
        }
        arc(x + r, y + r, 180.0, 270.0)
        arc(x + w - r, y + r, 270.0, 360.0)
        arc(x + w - r, y + h - r, 0.0, 90.0)
        arc(x + r, y + h - r, 90.0, 180.0)
        return points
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

    private fun drawTextureSubrect(
        texture: ResourceLocation,
        x: Float, y: Float, w: Float, h: Float,
        u0: Float, v0: Float, u1: Float, v1: Float,
        color: Int,
        nearest: Boolean
    ) {
        if (w <= 0f || h <= 0f || ((color ushr 24) and 0xFF) <= 0) {
            return
        }
        val hadTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
        mc.textureManager.bindTexture(texture)
        GlStateManager.enableTexture2D()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        val prevMin = runCatching {
            GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER)
        }.getOrDefault(GL11.GL_LINEAR)
        val prevMag = runCatching {
            GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER)
        }.getOrDefault(GL11.GL_LINEAR)
        val filter = if (nearest) GL11.GL_NEAREST else GL11.GL_LINEAR
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter)
        val cr = ((color shr 16) and 0xFF) / 255f
        val cg = ((color shr 8) and 0xFF) / 255f
        val cb = (color and 0xFF) / 255f
        val ca = ((color ushr 24) and 0xFF) / 255f
        setColor(cr, cg, cb, ca)
        try {
            GL11.glBegin(GL11.GL_QUADS)
            GL11.glTexCoord2f(u0, v0); GL11.glVertex2f(x, y)
            GL11.glTexCoord2f(u0, v1); GL11.glVertex2f(x, y + h)
            GL11.glTexCoord2f(u1, v1); GL11.glVertex2f(x + w, y + h)
            GL11.glTexCoord2f(u1, v0); GL11.glVertex2f(x + w, y)
            GL11.glEnd()
        } finally {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, prevMin)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, prevMag)
            resetColor()
            restoreTexture(hadTexture)
        }
    }

    private fun setColor(r: Float, g: Float, b: Float, a: Float) {
        GL11.glColor4f(r, g, b, a)
        GlStateManager.color(r, g, b, a)
    }

    private fun resetColor() {
        GL11.glColor4f(1f, 1f, 1f, 1f)
        GlStateManager.color(1f, 1f, 1f, 1f)
    }

    private fun restoreTexture(enabled: Boolean) {
        if (enabled) {
            GL11.glEnable(GL11.GL_TEXTURE_2D)
            GlStateManager.enableTexture2D()
        } else {
            GL11.glDisable(GL11.GL_TEXTURE_2D)
            GlStateManager.disableTexture2D()
        }
    }

    private fun clearContent() {
        if (entity == null && visAnim.isDone() && visAnim.value() <= 0.002f) {
            cachedName = ""
            health = 0f
            absorption = 0f
            cachedSkin = null
            isPlayerTarget = false
            cardPlaced = false
        }
    }

    private fun tick(): Float {
        val now = System.nanoTime()
        val delta = if (lastFrameNanos == 0L) 16f else min((now - lastFrameNanos) / 1_000_000f, 100f)
        lastFrameNanos = now
        return delta
    }

    private fun withAlpha(color: Color, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return (color.rgb and 0xFFFFFF) or (a shl 24)
    }

    private fun scaleAlpha(color: Color, factor: Float): Int {
        val a = (color.alpha * factor.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        return (color.rgb and 0xFFFFFF) or (a shl 24)
    }

    private fun scaleAlpha(color: Int, factor: Float): Int {
        val a = ((((color ushr 24) and 0xFF) * factor.coerceIn(0f, 1f))).roundToInt().coerceIn(0, 255)
        return (color and 0xFFFFFF) or (a shl 24)
    }

    private fun mixSrgb(from: Color, to: Color, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val fr = from.rgb
        val tr = to.rgb
        val r = (((fr shr 16) and 0xFF) + (((tr shr 16) and 0xFF) - ((fr shr 16) and 0xFF)) * k).roundToInt()
        val g = (((fr shr 8) and 0xFF) + (((tr shr 8) and 0xFF) - ((fr shr 8) and 0xFF)) * k).roundToInt()
        val b = ((fr and 0xFF) + ((tr and 0xFF) - (fr and 0xFF)) * k).roundToInt()
        return (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    }

    private fun mixLinear(from: Color, to: Color, t: Float): Int {
        val k = t.coerceIn(0f, 1f).toDouble()
        val fr = from.rgb
        val tr = to.rgb
        fun lin(c: Int): Double {
            val v = c / 255.0
            return if (v <= 0.040449936) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        fun srgb(v: Double): Int {
            val x = if (v <= 0.0031308) v * 12.92 else 1.055 * Math.pow(v, 1.0 / 2.4) - 0.055
            return Math.round(x * 255.0).toInt().coerceIn(0, 255)
        }
        val r = srgb(lin((fr shr 16) and 0xFF) + (lin((tr shr 16) and 0xFF) - lin((fr shr 16) and 0xFF)) * k)
        val g = srgb(lin((fr shr 8) and 0xFF) + (lin((tr shr 8) and 0xFF) - lin((fr shr 8) and 0xFF)) * k)
        val b = srgb(lin(fr and 0xFF) + (lin(tr and 0xFF) - lin(fr and 0xFF)) * k)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}

private class Anim(initial: Float) {
    private var current = initial
    private var target = initial
    private var start = initial
    private var duration = 0f
    private var elapsed = 0f
    private var ease: Ease = Ease.DECELERATE

    fun to(newTarget: Float, durationMs: Float, easing: Ease) {
        if (newTarget == target) {
            return
        }
        start = value()
        target = newTarget
        duration = durationMs.coerceAtLeast(0f)
        ease = easing
        elapsed = 0f
    }

    fun set(v: Float) {
        current = v
        target = v
        duration = 0f
        elapsed = 0f
    }

    fun update(deltaMs: Float) {
        if (!isDone()) {
            elapsed = min(elapsed + deltaMs, duration)
        }
    }

    fun isDone(): Boolean = duration <= 0f || elapsed >= duration

    fun value(): Float =
        if (duration <= 0f) target else start + (target - start) * ease.get(elapsed / duration)
}

private class Ease(
    private val x1: Double,
    private val y1: Double,
    private val x2: Double,
    private val y2: Double
) {
    fun get(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        return bezierY(solveX(t.toDouble())).toFloat()
    }

    private fun solveX(x: Double): Double {
        var current = x
        for (i in 0..7) {
            val error = bezierX(current) - x
            if (Math.abs(error) < 1.0E-6) return current
            val derivative = bezierDX(current)
            if (Math.abs(derivative) < 1.0E-6) break
            current -= error / derivative
        }
        var lo = 0.0
        var hi = 1.0
        current = x
        while (lo < hi) {
            val error = bezierX(current) - x
            if (Math.abs(error) < 1.0E-6) return current
            if (error < 0.0) lo = current else hi = current
            val next = (lo + hi) / 2.0
            if (Math.abs(next - current) < 1.0E-9) return current
            current = next
        }
        return current
    }

    private fun bezierX(t: Double): Double {
        val inv = 1.0 - t
        return 3.0 * inv * inv * t * x1 + 3.0 * inv * t * t * x2 + t * t * t
    }

    private fun bezierY(t: Double): Double {
        val inv = 1.0 - t
        return 3.0 * inv * inv * t * y1 + 3.0 * inv * t * t * y2 + t * t * t
    }

    private fun bezierDX(t: Double): Double {
        val inv = 1.0 - t
        return 3.0 * inv * inv * x1 + 6.0 * inv * t * (x2 - x1) + 3.0 * t * t * (1.0 - x2)
    }

    companion object {
        val EMPHASIZED_DECELERATE = Ease(0.2, 0.0, 0.0, 1.0)
        val DECELERATE = Ease(0.0, 0.0, 0.0, 1.0)
        val EMPHASIZED = Ease(0.05, 0.7, 0.1, 1.0)
        val EMPHASIZED_ACCELERATE = Ease(0.3, 0.0, 1.0, 1.0)
    }
}

private class TargetHudParticles {

    private class Particle {
        var x = 0f
        var y = 0f
        var vxFast = 0f
        var vyFast = 0f
        var vxSlow = 0f
        var vySlow = 0f
        var size = 0f
        var alpha = 0f
        var age = 0f
        var color = 0
    }

    private val particles = ArrayList<Particle>()
    private val random = Random()

    fun burst(x: Float, y: Float, count: Int, force: Float, accent: Int, accentAlt: Int) {
        var i = 0
        while (i < count && particles.size < MAX) {
            val p = Particle()
            p.x = x
            p.y = y
            val angle = random.nextFloat() * (Math.PI * 2.0).toFloat()
            val speed = (SPEED_MIN + random.nextFloat() * (SPEED_MAX - SPEED_MIN)) * force
            val cs = cos(angle.toDouble()).toFloat() * speed
            val sn = sin(angle.toDouble()).toFloat() * speed
            p.vxFast = cs * FAST_SHARE
            p.vyFast = sn * FAST_SHARE
            p.vxSlow = cs * SLOW_SHARE
            p.vySlow = sn * SLOW_SHARE
            p.size = 2.0f + random.nextFloat() * 2.4f
            p.color = mixSrgbLocal(accent, accentAlt, random.nextFloat())
            p.alpha = 40f + random.nextFloat() * 215f
            particles.add(p)
            i++
        }
    }

    fun update(deltaMs: Float) {
        if (particles.isEmpty()) {
            return
        }
        val ms = deltaMs.coerceIn(0f, 100f)
        val fastDecay = exp(-ms / FAST_TAU)
        val slowDecay = exp(-ms / SLOW_TAU)
        val fastTravel = FAST_TAU * (1f - fastDecay)
        val slowTravel = SLOW_TAU * (1f - slowDecay)
        val iterator = particles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.x += p.vxFast * fastTravel + p.vxSlow * slowTravel
            p.y += p.vyFast * fastTravel + p.vySlow * slowTravel
            p.vxFast *= fastDecay
            p.vyFast *= fastDecay
            p.vxSlow *= slowDecay
            p.vySlow *= slowDecay
            p.alpha -= ms * FADE_PER_MS
            p.age += ms
            if (p.alpha <= 0f || p.age >= MAX_AGE) {
                iterator.remove()
            }
        }
    }

    fun render(alphaScale: Float) {
        if (particles.isEmpty() || alphaScale <= 0f) {
            return
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT or GL11.GL_LIGHTING_BIT or GL11.GL_COLOR_BUFFER_BIT or GL11.GL_CURRENT_BIT)
        try {
            GL11.glEnable(GL11.GL_BLEND)
            GL11.glDisable(GL11.GL_TEXTURE_2D)
            GL11.glDisable(GL11.GL_LIGHTING)
            GL11.glDisable(GL11.GL_CULL_FACE)
            GL11.glShadeModel(GL11.GL_SMOOTH)
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
            for (p in particles) {
                val alpha = (p.alpha / 255f).coerceIn(0f, 1f)
                if (alpha <= 0f) {
                    continue
                }
                drawCircle(
                    p.x + p.size / 2f, p.y + p.size / 2f, p.size / 2f,
                    withAlphaLocal(p.color, alpha * alphaScale)
                )
            }
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE)
            for (p in particles) {
                val alpha = (p.alpha / 255f).coerceIn(0f, 1f) * alphaScale
                if (alpha > 0f) {
                    glow(p.x + p.size / 2f, p.y + p.size / 2f, p.size * GLOW_SCALE + GLOW_PAD, p.color, alpha * GLOW_STRENGTH)
                }
            }
        } finally {
            GL11.glPopAttrib()
        }
    }

    fun clear() {
        particles.clear()
    }

    companion object {
        private const val MAX_AGE = 3000f
        private const val FADE_PER_MS = 1f / 18f
        private const val MAX = 260
        private const val SPEED_MIN = 0.18f
        private const val SPEED_MAX = 0.40f
        private const val FAST_SHARE = 0.86f
        private const val SLOW_SHARE = 0.14f
        private const val FAST_TAU = 95f
        private const val SLOW_TAU = 780f
        private const val GLOW_SCALE = 1.15f
        private const val GLOW_PAD = 2.2f
        private const val GLOW_STRENGTH = 0.40f
        private const val SEGMENTS = 14

        fun halo(centerX: Float, centerY: Float, radius: Float, color: Int, alpha: Float) {
            if (radius <= 0f || alpha <= 0f) {
                return
            }
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT or GL11.GL_LIGHTING_BIT or GL11.GL_COLOR_BUFFER_BIT or GL11.GL_CURRENT_BIT
            )
            try {
                GL11.glEnable(GL11.GL_BLEND)
                GL11.glDisable(GL11.GL_TEXTURE_2D)
                GL11.glDisable(GL11.GL_LIGHTING)
                GL11.glDisable(GL11.GL_CULL_FACE)
                GL11.glShadeModel(GL11.GL_SMOOTH)
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE)
                glow(centerX, centerY, radius, color, alpha)
            } finally {
                GL11.glPopAttrib()
            }
        }

        private fun glow(centerX: Float, centerY: Float, radius: Float, color: Int, alpha: Float) {
            val r = ((color shr 16) and 0xFF) / 255f
            val g = ((color shr 8) and 0xFF) / 255f
            val b = (color and 0xFF) / 255f
            val inner = radius * 0.30f
            val middle = radius * 0.66f
            val innerAlpha = alpha * 0.62f
            val middleAlpha = alpha * 0.20f

            GL11.glBegin(GL11.GL_TRIANGLE_FAN)
            GL11.glColor4f(r, g, b, alpha)
            GL11.glVertex2f(centerX, centerY)
            for (i in 0..SEGMENTS) {
                val angle = Math.PI * 2.0 * i / SEGMENTS
                GL11.glColor4f(r, g, b, innerAlpha)
                GL11.glVertex2f(
                    centerX + cos(angle).toFloat() * inner,
                    centerY + sin(angle).toFloat() * inner
                )
            }
            GL11.glEnd()

            ring(centerX, centerY, inner, middle, innerAlpha, middleAlpha, r, g, b)
            ring(centerX, centerY, middle, radius, middleAlpha, 0f, r, g, b)
            GL11.glColor4f(1f, 1f, 1f, 1f)
        }

        private fun ring(
            centerX: Float, centerY: Float, from: Float, to: Float,
            fromAlpha: Float, toAlpha: Float, r: Float, g: Float, b: Float
        ) {
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
            for (i in 0..SEGMENTS) {
                val angle = Math.PI * 2.0 * i / SEGMENTS
                val cs = cos(angle).toFloat()
                val sn = sin(angle).toFloat()
                GL11.glColor4f(r, g, b, fromAlpha)
                GL11.glVertex2f(centerX + cs * from, centerY + sn * from)
                GL11.glColor4f(r, g, b, toAlpha)
                GL11.glVertex2f(centerX + cs * to, centerY + sn * to)
            }
            GL11.glEnd()
        }

        private fun drawCircle(cx: Float, cy: Float, radius: Float, color: Int) {
            if (radius <= 0f || ((color ushr 24) and 0xFF) <= 0) {
                return
            }
            val r = ((color shr 16) and 0xFF) / 255f
            val g = ((color shr 8) and 0xFF) / 255f
            val b = (color and 0xFF) / 255f
            val a = ((color ushr 24) and 0xFF) / 255f
            GL11.glColor4f(r, g, b, a)
            GL11.glBegin(GL11.GL_TRIANGLE_FAN)
            GL11.glVertex2f(cx, cy)
            for (i in 0..SEGMENTS) {
                val angle = Math.PI * 2.0 * i / SEGMENTS
                GL11.glVertex2f(cx + cos(angle).toFloat() * radius, cy + sin(angle).toFloat() * radius)
            }
            GL11.glEnd()
        }

        private fun withAlphaLocal(color: Int, alpha: Float): Int {
            val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
            return (color and 0xFFFFFF) or (a shl 24)
        }

        private fun mixSrgbLocal(from: Int, to: Int, t: Float): Int {
            val k = t.coerceIn(0f, 1f)
            val r = (((from shr 16) and 0xFF) + (((to shr 16) and 0xFF) - ((from shr 16) and 0xFF)) * k).roundToInt()
            val g = (((from shr 8) and 0xFF) + (((to shr 8) and 0xFF) - ((from shr 8) and 0xFF)) * k).roundToInt()
            val b = ((from and 0xFF) + ((to and 0xFF) - (from and 0xFF)) * k).roundToInt()
            return (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
        }
    }
}
