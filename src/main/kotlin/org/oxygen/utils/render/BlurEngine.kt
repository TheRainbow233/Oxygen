package org.oxygen.utils.render

import org.oxygen.utils.Helper
import org.oxygen.Oxygen
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.shader.Framebuffer
import net.minecraft.entity.player.EntityPlayer
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL20
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object BlurEngine {

    enum class Kernel {
        JELLO,

        KAWASE
    }

    class Glow @JvmOverloads constructor(
        val color: Int = BlurEngine.DEFAULT_GLOW_COLOR,
        val size: Float = 8f,
        val opacity: Float = 0.6f
    )

    @JvmField
    var strength: Float = 1f

    @JvmField
    var kernel: Kernel = Kernel.JELLO

    @JvmField
    var glow: Glow? = null

    @JvmStatic
    fun isAvailable(): Boolean =
        !unavailable && OpenGlHelper.shadersSupported && mc.renderViewEntity is EntityPlayer

    @JvmStatic
    fun panel(x: Float, y: Float, width: Float, height: Float): Panel = Panel(x, y, width, height)

    @JvmStatic
    fun rect(x: Float, y: Float, width: Float, height: Float): Boolean = Panel(x, y, width, height).draw()

    @JvmStatic
    fun roundRect(x: Float, y: Float, width: Float, height: Float, radius: Float): Boolean =
        Panel(x, y, width, height).round(radius).draw()

    @JvmStatic
    fun invalidate() {
        release()
    }

    class Panel internal constructor(
        internal val x: Float,
        internal val y: Float,
        internal val width: Float,
        internal val height: Float
    ) {
        internal var radiusValue: Float = 0f
        internal var tintValue: Int = 0
        internal var overlayValue: Boolean = true
        internal var glowSpec: Glow? = null
        internal var glowOverridden: Boolean = false

        fun round(radius: Float): Panel {
            this.radiusValue = radius
            return this
        }

        fun tint(argb: Int): Panel {
            this.tintValue = argb
            return this
        }

        fun overlay(value: Boolean): Panel {
            this.overlayValue = value
            return this
        }

        fun glow(glow: Glow?): Panel {
            this.glowSpec = glow
            this.glowOverridden = true
            return this
        }

        @JvmOverloads
        fun glow(
            color: Int = BlurEngine.DEFAULT_GLOW_COLOR,
            size: Float = 8f,
            opacity: Float = 0.6f
        ): Panel = glow(Glow(color, size, opacity))

        fun noGlow(): Panel = glow(null)

        fun draw(): Boolean = render(this)
    }

    private val mc = Minecraft.getMinecraft()

    private const val ITERATIONS = 2

    private const val JELLO_MAX_RADIUS = 35f

    private const val JELLO_MAX_TAPS = 40

    private const val SELF_CHECK_LIMIT = 4

    private const val BLUR_EDGE_MARGIN = 2

    private const val KAWASE_MAX_OFFSET = 3.4f

    private const val GL_LINEAR = 9729

    private const val GL_CLAMP_TO_EDGE = 33071

    private const val GL_FRAMEBUFFER = 36160
    private const val GL_FRAMEBUFFER_BINDING = 36006
    private const val GL_READ_BUFFER = 3073
    private const val GL_COLOR_ATTACHMENT0 = 36064
    private const val GL_DEPTH_ATTACHMENT = 36096
    private const val GL_STENCIL_ATTACHMENT = 36128
    private const val GL_DEPTH_COMPONENT24 = 33190
    private const val GL_DEPTH24_STENCIL8 = 35056
    private const val GL_RENDERBUFFER = 36161
    private const val GL_ACTIVE_TEXTURE = 34016

    private val buffers = ArrayList<Framebuffer>()

    private var scratch: Framebuffer? = null

    private var scene: Framebuffer? = null

    private var output: Framebuffer? = null

    private var jello: ShaderProgram? = null
    private var down: ShaderProgram? = null
    private var up: ShaderProgram? = null

    private var stencilRenderbuffer = -1

    private var unavailable = false

    private var lastFrame = -1L

    private var sceneValid = false

    private var contentReady = false

    private val covered = ArrayList<Region>(8)

    private var selfCheckCount = 0
    private var selfCheckFrame = -1000L

    private var savedBlend = false
    private var savedDepth = false
    private var savedAlphaTest = false
    private var savedCullFace = false
    private var savedLighting = false
    private var savedTexture = false
    private var savedScissor = false
    private var savedStencil = false
    private var savedFog = false
    private var savedPolygonOffsetFill = false
    private var savedPolygonOffsetLine = false
    private var savedShadeModel = GL11.GL_SMOOTH
    private var savedDepthMask = true
    private val savedColorMask = IntArray(4)
    private val savedScissorBox = IntArray(4)

    private val savedPolygonMode = IntArray(2) { GL11.GL_FILL }

    private val colorMaskBuffer = BufferUtils.createIntBuffer(16)
    private val scissorBuffer = BufferUtils.createIntBuffer(16)
    private val polygonModeBuffer = BufferUtils.createIntBuffer(16)

    private class Region(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top

        fun contains(other: Region): Boolean =
            other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom
    }

    internal fun render(panel: Panel): Boolean {
        if (!isAvailable()) {
            return false
        }
        if (!(panel.width > 0f) || !(panel.height > 0f)
            || !panel.x.isFinite() || !panel.y.isFinite()
            || !panel.width.isFinite() || !panel.height.isFinite()
        ) {
            return false
        }
        if (!ensureReady()) {
            return false
        }

        return try {
            beginFrame()
            saveState()
            val previousTextureUnit = GL11.glGetInteger(GL_ACTIVE_TEXTURE)
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            try {
                preparePipelineState()
                if (!captureScene()) {
                    return false
                }
                val sr = ScaledResolution(mc)
                val factorX = mc.displayWidth.toFloat() / sr.scaledWidth.coerceAtLeast(1)
                val factorY = mc.displayHeight.toFloat() / sr.scaledHeight.coerceAtLeast(1)
                val blurred = if (kernel == Kernel.JELLO) {
                    blurRegionJello(panel, factorX, factorY)
                } else {
                    blurFullKawase()
                }
                if (!blurred || output == null) {
                    return false
                }
                mc.framebuffer?.bindFramebuffer(true)

                val glowToDraw = if (panel.glowOverridden) panel.glowSpec else glow
                if (glowToDraw != null) {
                    drawGlow(panel, glowToDraw, factorX)
                }
                blit(panel, factorX, factorY)
                if (panel.tintValue != 0) {
                    drawTint(panel, factorX)
                }
                selfCheckOnce(panel, factorX, factorY)
                true
            } finally {
                mc.framebuffer?.bindFramebuffer(true)
                GlStateManager.setActiveTexture(previousTextureUnit)
                if (panel.overlayValue) {
                    mc.entityRenderer.setupOverlayRendering()
                }
                restoreState()
            }
        } catch (t: Throwable) {
            Oxygen.logger.error("[Blur] 渲染失败，已停用模糊", t)
            release()
            unavailable = true
            false
        }
    }

    private fun beginFrame() {
        val frame = Helper.frameCount
        if (frame == lastFrame) {
            return
        }
        lastFrame = frame
        sceneValid = false
        contentReady = false
        covered.clear()
    }

    private fun level(): Float = strength.coerceIn(0f, 1f)

    private fun captureScene(): Boolean {
        if (sceneValid) {
            return true
        }
        val width = mc.displayWidth
        val height = mc.displayHeight
        if (width <= 0 || height <= 0) {
            return false
        }

        var target = scene
        if (target == null || target.framebufferWidth != width || target.framebufferHeight != height) {
            target?.deleteFramebuffer()
            target = Framebuffer(width, height, false)
            target.setFramebufferFilter(GL_LINEAR)
            setEdgeClamp(target.framebufferTexture)
            scene = target
        }

        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        val previousFramebuffer = GL11.glGetInteger(GL_FRAMEBUFFER_BINDING)
        val previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
        try {
            GL11.glReadBuffer(
                if (previousFramebuffer == 0) GL11.GL_BACK else GL_COLOR_ATTACHMENT0
            )
            GlStateManager.bindTexture(target.framebufferTexture)
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height)
        } finally {
            GlStateManager.bindTexture(previousTexture)
            GL11.glReadBuffer(
                if (previousFramebuffer == 0) GL11.GL_BACK else GL_COLOR_ATTACHMENT0
            )
        }
        sceneValid = true
        return true
    }

    private fun blurRegionJello(panel: Panel, factorX: Float, factorY: Float): Boolean {
        val shader = jello ?: return false
        val src = scene ?: return false
        val horizontal = buffers.getOrNull(0) ?: return false
        val dst = scratch ?: return false

        val fullWidth = src.framebufferWidth
        val fullHeight = src.framebufferHeight
        val region = Region(
            (kotlin.math.floor(panel.x * factorX).toInt() - BLUR_EDGE_MARGIN).coerceIn(0, fullWidth),
            (kotlin.math.floor(panel.y * factorY).toInt() - BLUR_EDGE_MARGIN).coerceIn(0, fullHeight),
            (kotlin.math.ceil((panel.x + panel.width) * factorX).toInt() + BLUR_EDGE_MARGIN).coerceIn(0, fullWidth),
            (kotlin.math.ceil((panel.y + panel.height) * factorY).toInt() + BLUR_EDGE_MARGIN).coerceIn(0, fullHeight)
        )
        if (region.width <= 0 || region.height <= 0) {
            return false
        }
        output = dst
        if (covered.any { it.contains(region) }) {
            return true
        }

        val radius = (JELLO_MAX_RADIUS * level()).roundToInt().coerceIn(0, JELLO_MAX_TAPS)

        scissorTarget(horizontal, region.left, region.top - radius - 1, region.right, region.bottom + radius + 1)
        beginPass(horizontal, clear = false)
        shader.use()
        GlStateManager.bindTexture(src.framebufferTexture)
        shader.uniform1i("inTexture", 0)
        shader.uniform2f("iResolution", horizontal.framebufferWidth.toFloat(), horizontal.framebufferHeight.toFloat())
        shader.uniform2f("uTexel", 1f / fullWidth, 1f / fullHeight)
        shader.uniform2f("uDir", 1f, 0f)
        shader.uniform1f("uRadius", radius.toFloat())
        drawFullscreenQuad()
        endPass(shader)

        scissorTarget(dst, region.left, region.top, region.right, region.bottom)
        beginPass(dst, clear = false)
        shader.use()
        GlStateManager.bindTexture(horizontal.framebufferTexture)
        shader.uniform1i("inTexture", 0)
        shader.uniform2f("iResolution", dst.framebufferWidth.toFloat(), dst.framebufferHeight.toFloat())
        shader.uniform2f("uTexel", 1f / horizontal.framebufferWidth, 1f / horizontal.framebufferHeight)
        shader.uniform2f("uDir", 0f, 1f)
        shader.uniform1f("uRadius", radius.toFloat())
        drawFullscreenQuad()
        endPass(shader)

        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        covered.add(region)
        return true
    }

    private fun blurFullKawase(): Boolean {
        val src = scene ?: return false
        val downShader = down ?: return false
        val upShader = up ?: return false
        if (buffers.size <= ITERATIONS) {
            return false
        }
        if (contentReady) {
            return true
        }

        val offset = KAWASE_MAX_OFFSET * level()
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        pass(buffers[1], src.framebufferTexture, downShader, offset)
        for (i in 1 until ITERATIONS) {
            pass(buffers[i + 1], buffers[i].framebufferTexture, downShader, offset)
        }
        for (i in ITERATIONS downTo 1) {
            pass(buffers[i - 1], buffers[i].framebufferTexture, upShader, offset)
        }
        output = buffers[0]
        contentReady = true
        return true
    }

    private fun blit(panel: Panel, factorX: Float, factorY: Float) {
        val target = output ?: return
        val radius = panel.radiusValue.coerceIn(0f, minOf(panel.width, panel.height) / 2f)

        normalizeDrawState(blend = false)
        GL11.glEnable(GL11.GL_TEXTURE_2D)
        GlStateManager.enableTexture2D()
        GL11.glColorMask(true, true, true, false)
        GlStateManager.colorMask(true, true, true, false)
        resetColor()
        GlStateManager.bindTexture(target.framebufferTexture)

        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL_LINEAR)

        val displayWidth = mc.displayWidth.toFloat()
        val displayHeight = mc.displayHeight.toFloat()
        val uMax = target.framebufferWidth.toFloat() / target.framebufferTextureWidth
        val vMax = target.framebufferHeight.toFloat() / target.framebufferTextureHeight

        GL11.glBegin(GL11.GL_TRIANGLES)
        emitRoundedRect(panel.x, panel.y, panel.width, panel.height, radius, factorX) { px, py ->
            GL11.glTexCoord2f(
                (px * factorX / displayWidth * uMax).coerceIn(0f, uMax),
                ((1f - py * factorY / displayHeight) * vMax).coerceIn(0f, vMax)
            )
            GL11.glVertex2f(px, py)
        }
        GL11.glEnd()
        GlStateManager.bindTexture(0)
    }

    private fun selfCheckOnce(panel: Panel, factorX: Float, factorY: Float) {
        if (selfCheckCount >= SELF_CHECK_LIMIT) {
            return
        }
        val frame = Helper.frameCount
        if (selfCheckCount > 0 && frame - selfCheckFrame < 120L) {
            return
        }
        selfCheckCount++
        selfCheckFrame = frame
        val x = (panel.x + panel.width / 2f) * factorX
        val y = (panel.y + panel.height / 2f) * factorY
        val scenePixel = scene?.let { readPixel(it, x, y) } ?: "无"
        val outputPixel = output?.let { readPixel(it, x, y) } ?: "无"
        val binding = GL11.glGetInteger(GL_FRAMEBUFFER_BINDING)
        Oxygen.logger.info(
            "[Blur] 自检 #$selfCheckCount / 内核 $kernel / 绑定 FBO=$binding" +
                    " / 面板=${panel.x},${panel.y} ${panel.width}x${panel.height}" +
                    " / 发光=${if (panel.glowOverridden) panel.glowSpec?.size ?: "关" else glow?.size ?: "关"}" +
                    " / 进入时 alphaTest=$savedAlphaTest stencil=$savedStencil" +
                    " polygon=${savedPolygonMode[0]}/${savedPolygonMode[1]}(6914=填充 6913=线框)" +
                    " shade=$savedShadeModel(7425=平滑 7424=平面)" +
                    "：面板中心 scene=$scenePixel output=$outputPixel"
        )
        mc.framebuffer?.bindFramebuffer(true)
    }

    private fun readPixel(fb: Framebuffer, x: Float, y: Float): String {
        if (fb.framebufferWidth <= 0 || fb.framebufferHeight <= 0) {
            return "空缓冲"
        }
        fb.bindFramebuffer(false)
        GL11.glReadBuffer(GL_COLOR_ATTACHMENT0)
        val buffer = BufferUtils.createByteBuffer(4)
        GL11.glReadPixels(
            x.toInt().coerceIn(0, fb.framebufferWidth - 1),
            (fb.framebufferHeight - 1 - y.toInt()).coerceIn(0, fb.framebufferHeight - 1),
            1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer
        )
        return "${buffer.get(0).toInt() and 0xFF},${buffer.get(1).toInt() and 0xFF}," +
                "${buffer.get(2).toInt() and 0xFF},${buffer.get(3).toInt() and 0xFF}"
    }
    private fun drawGlow(panel: Panel, glow: Glow, factor: Float) {
        val size = glow.size
        val opacity = glow.opacity
        if (!(size > 0f) || !(opacity > 0f) || !size.isFinite() || !opacity.isFinite()) {
            return
        }
        val baseRadius = panel.radiusValue.coerceIn(0f, minOf(panel.width, panel.height) / 2f)
        val segments = ((baseRadius + size) * factor / 5f).roundToInt().coerceIn(3, 8)

        prepareColorDraw()
        GL11.glBegin(GL11.GL_TRIANGLES)
        for (i in 0 until GLOW_STEPS) {
            val inner = size * (1f - i.toFloat() / GLOW_STEPS)
            val outer = size * (1f - (i + 1f) / GLOW_STEPS)
            emitGlowRing(
                panel.x, panel.y, panel.width, panel.height, baseRadius,
                inner, outer, segments,
                glowAlpha(opacity, inner / size),
                glowAlpha(opacity, outer / size),
                glow.color
            )
        }
        GL11.glEnd()
        resetColor()
    }

    private fun glowAlpha(opacity: Float, t: Float): Float {
        val k = (1f - t).coerceIn(0f, 1f)
        return opacity * k * k
    }

    private fun emitGlowRing(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        inner: Float,
        outer: Float,
        segments: Int,
        innerAlpha: Float,
        outerAlpha: Float,
        color: Int
    ) {
        val count = 4 * (segments + 1)
        val innerPoints = FloatArray(count * 2)
        val outerPoints = FloatArray(count * 2)
        fillGlowOutline(x, y, width, height, radius, inner, segments, innerPoints)
        fillGlowOutline(x, y, width, height, radius, outer, segments, outerPoints)

        for (j in 0 until count) {
            val k = (j + 1) % count
            val ix0 = innerPoints[j * 2]
            val iy0 = innerPoints[j * 2 + 1]
            val ix1 = innerPoints[k * 2]
            val iy1 = innerPoints[k * 2 + 1]
            val ox0 = outerPoints[j * 2]
            val oy0 = outerPoints[j * 2 + 1]
            val ox1 = outerPoints[k * 2]
            val oy1 = outerPoints[k * 2 + 1]

            glColor(color, innerAlpha)
            GL11.glVertex2f(ix0, iy0)
            GL11.glVertex2f(ix1, iy1)
            glColor(color, outerAlpha)
            GL11.glVertex2f(ox1, oy1)

            glColor(color, innerAlpha)
            GL11.glVertex2f(ix0, iy0)
            glColor(color, outerAlpha)
            GL11.glVertex2f(ox1, oy1)
            GL11.glVertex2f(ox0, oy0)
        }
    }

    private fun fillGlowOutline(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        expand: Float,
        segments: Int,
        out: FloatArray
    ) {
        val r = (radius + expand).coerceAtLeast(0f)
        val centers = floatArrayOf(
            x + radius, y + radius,
            x + width - radius, y + radius,
            x + width - radius, y + height - radius,
            x + radius, y + height - radius
        )
        var index = 0
        for (c in 0 until 4) {
            val cx = centers[c * 2]
            val cy = centers[c * 2 + 1]
            val start = 270f - 90f * c
            for (i in 0..segments) {
                val a = Math.toRadians((start - 90f * i / segments).toDouble())
                out[index++] = cx + r * sin(a).toFloat()
                out[index++] = cy + r * cos(a).toFloat()
            }
        }
    }

    private fun drawTint(panel: Panel, factor: Float) {
        val argb = panel.tintValue
        val alpha = ((argb ushr 24) and 0xFF) / 255f
        if (alpha <= 0f) {
            return
        }
        prepareColorDraw()
        glColor(argb, alpha)
        GL11.glBegin(GL11.GL_TRIANGLES)
        emitRoundedRect(panel.x, panel.y, panel.width, panel.height, panel.radiusValue, factor) { px, py ->
            GL11.glVertex2f(px, py)
        }
        GL11.glEnd()
        resetColor()
    }

    private fun normalizeDrawState(blend: Boolean) {
        if (blend) {
            GL11.glEnable(GL11.GL_BLEND)
            GlStateManager.enableBlend()
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
        } else {
            GL11.glDisable(GL11.GL_BLEND)
            GlStateManager.disableBlend()
        }
        GL11.glDisable(GL11.GL_TEXTURE_2D)
        GlStateManager.disableTexture2D()
        GL11.glDisable(GL11.GL_ALPHA_TEST)
        GlStateManager.disableAlpha()
        GL11.glDisable(GL11.GL_DEPTH_TEST)
        GlStateManager.disableDepth()
        GL11.glDisable(GL11.GL_CULL_FACE)
        GlStateManager.disableCull()
        GL11.glDisable(GL11.GL_LIGHTING)
        GlStateManager.disableLighting()

        GL11.glDisable(GL11.GL_STENCIL_TEST)
        GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL)
        GL11.glShadeModel(GL11.GL_SMOOTH)
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL)
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_LINE)
        GL11.glDisable(GL11.GL_FOG)
        GlStateManager.disableFog()

        GL11.glDepthMask(false)
        GlStateManager.depthMask(false)
    }

    private fun prepareColorDraw() {
        normalizeDrawState(blend = true)
        resetColor()
    }

    private fun glColor(argb: Int, alpha: Float) {
        GL11.glColor4f(
            ((argb shr 16) and 0xFF) / 255f,
            ((argb shr 8) and 0xFF) / 255f,
            (argb and 0xFF) / 255f,
            alpha.coerceIn(0f, 1f)
        )
    }

    private fun resetColor() {
        GL11.glColor4f(1f, 1f, 1f, 1f)
        GlStateManager.color(1f, 1f, 1f, 1f)
    }

    private inline fun emitRoundedRect(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        factor: Float,
        vertex: (Float, Float) -> Unit
    ) {
        val r = radius.coerceIn(0f, minOf(width, height) / 2f)
        if (r < 0.5f) {
            quad(x, y, x + width, y + height, vertex)
            return
        }
        quad(x + r, y, x + width - r, y + height, vertex)
        quad(x, y + r, x + r, y + height - r, vertex)
        quad(x + width - r, y + r, x + width, y + height - r, vertex)

        val segments = (r * factor).roundToInt().coerceIn(6, 24)
        corner(x + r, y + r, 180f, r, segments, vertex)
        corner(x + width - r, y + r, 90f, r, segments, vertex)
        corner(x + r, y + height - r, 270f, r, segments, vertex)
        corner(x + width - r, y + height - r, 0f, r, segments, vertex)
    }

    private inline fun quad(x0: Float, y0: Float, x1: Float, y1: Float, vertex: (Float, Float) -> Unit) {
        vertex(x0, y0); vertex(x1, y0); vertex(x1, y1)
        vertex(x0, y0); vertex(x1, y1); vertex(x0, y1)
    }

    private inline fun corner(
        cx: Float,
        cy: Float,
        startAngle: Float,
        radius: Float,
        segments: Int,
        vertex: (Float, Float) -> Unit
    ) {
        for (i in 0 until segments) {
            val a0 = Math.toRadians((startAngle + 90f * i / segments).toDouble())
            val a1 = Math.toRadians((startAngle + 90f * (i + 1) / segments).toDouble())
            vertex(cx, cy)
            vertex(cx + radius * sin(a1).toFloat(), cy + radius * cos(a1).toFloat())
            vertex(cx + radius * sin(a0).toFloat(), cy + radius * cos(a0).toFloat())
        }
    }

    private fun ensureReady(): Boolean {
        if (unavailable) {
            return false
        }
        val full = buffers.firstOrNull()
        if (jello != null && down != null && up != null && scratch != null
            && full != null && buffers.size > ITERATIONS
            && full.framebufferWidth == mc.displayWidth
            && full.framebufferHeight == mc.displayHeight
        ) {
            return true
        }
        return init()
    }

    private fun init(): Boolean {
        if (unavailable) {
            return false
        }
        release()

        return try {
            val vertex = readShader("overlay.vsh")
            jello = ShaderProgram(vertex, readShader("jello_blur.fsh"))
            down = ShaderProgram(vertex, readShader("kawase_down.fsh"))
            up = ShaderProgram(vertex, readShader("kawase_up.fsh"))
            setup(ITERATIONS)
            lastFrame = -1L
            selfCheckCount = 0
            selfCheckFrame = -1000L

            installStencilBuffer()

            Oxygen.logger.info(
                "[Blur] 已初始化：${mc.displayWidth}x${mc.displayHeight} / 内核 ${kernel.name} / $ITERATIONS 级"
            )
            true
        } catch (t: Throwable) {
            Oxygen.logger.error("[Blur] 初始化失败，模糊已停用（不会每帧重试）", t)
            release()
            unavailable = true
            false
        }
    }

    private fun setup(iterations: Int) {
        buffers.forEach { runCatching { it.deleteFramebuffer() } }
        buffers.clear()
        scratch?.let { runCatching { it.deleteFramebuffer() } }
        scratch = null
        output = null

        val full = Framebuffer(mc.displayWidth.coerceAtLeast(1), mc.displayHeight.coerceAtLeast(1), false)
        full.setFramebufferFilter(GL_LINEAR)
        setEdgeClamp(full.framebufferTexture)
        buffers.add(full)

        for (i in 1..iterations) {
            val fb = Framebuffer(
                (mc.displayWidth shr i).coerceAtLeast(1),
                (mc.displayHeight shr i).coerceAtLeast(1),
                false
            )
            fb.setFramebufferFilter(GL_LINEAR)
            setEdgeClamp(fb.framebufferTexture)
            buffers.add(fb)
        }

        val scratchBuffer = Framebuffer(
            mc.displayWidth.coerceAtLeast(1),
            mc.displayHeight.coerceAtLeast(1),
            false
        )
        scratchBuffer.setFramebufferFilter(GL_LINEAR)
        setEdgeClamp(scratchBuffer.framebufferTexture)
        scratch = scratchBuffer
    }

    private fun setEdgeClamp(texture: Int) {
        GlStateManager.bindTexture(texture)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        GlStateManager.bindTexture(0)
    }

    private fun pass(target: Framebuffer, texture: Int, shader: ShaderProgram, offset: Float) {
        beginPass(target, clear = true)
        shader.use()
        GlStateManager.bindTexture(texture)
        shader.uniform1i("inTexture", 0)
        shader.uniform1i("check", 0)
        shader.uniform2f("offset", offset, offset)
        shader.uniform2f(
            "halfpixel",
            1.0f / target.framebufferWidth.toFloat(),
            1.0f / target.framebufferHeight.toFloat()
        )
        shader.uniform2f(
            "iResolution",
            target.framebufferWidth.toFloat(),
            target.framebufferHeight.toFloat()
        )
        drawFullscreenQuad()
        endPass(shader)
    }

    private fun beginPass(target: Framebuffer, clear: Boolean) {
        if (clear) {
            target.framebufferClear()
        }
        target.bindFramebuffer(true)

        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.ortho(0.0, 1.0, 1.0, 0.0, 1000.0, 3000.0)
        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.pushMatrix()
        GlStateManager.loadIdentity()
        GlStateManager.translate(0.0f, 0.0f, -2000.0f)
    }

    private fun endPass(shader: ShaderProgram?) {
        shader?.stop()
        GlStateManager.bindTexture(0)

        GlStateManager.matrixMode(GL11.GL_MODELVIEW)
        GlStateManager.popMatrix()
        GlStateManager.matrixMode(GL11.GL_PROJECTION)
        GlStateManager.popMatrix()
    }

    private fun drawFullscreenQuad() {
        GL11.glBegin(GL11.GL_QUADS)
        GL11.glTexCoord2f(0.0f, 1.0f); GL11.glVertex2f(0.0f, 0.0f)
        GL11.glTexCoord2f(1.0f, 1.0f); GL11.glVertex2f(1.0f, 0.0f)
        GL11.glTexCoord2f(1.0f, 0.0f); GL11.glVertex2f(1.0f, 1.0f)
        GL11.glTexCoord2f(0.0f, 0.0f); GL11.glVertex2f(0.0f, 1.0f)
        GL11.glEnd()
    }

    private fun scissorTarget(target: Framebuffer, left: Int, top: Int, right: Int, bottom: Int) {
        val l = left.coerceIn(0, target.framebufferWidth)
        val r = right.coerceIn(0, target.framebufferWidth)
        val t = top.coerceIn(0, target.framebufferHeight)
        val b = bottom.coerceIn(0, target.framebufferHeight)
        GL11.glEnable(GL11.GL_SCISSOR_TEST)
        GL11.glScissor(l, target.framebufferHeight - b, maxOf(0, r - l), maxOf(0, b - t))
    }

    private fun preparePipelineState() {
        normalizeDrawState(blend = false)
        GL11.glEnable(GL11.GL_TEXTURE_2D)
        GlStateManager.enableTexture2D()
        GL11.glColorMask(true, true, true, true)
        GlStateManager.colorMask(true, true, true, true)
        resetColor()
    }

    private fun installStencilBuffer() {
        val main = mc.framebuffer ?: return
        if (main.depthBuffer <= -1) {
            return
        }

        main.bindFramebuffer(true)
        val previousDepth = main.depthBuffer
        OpenGlHelper.glDeleteRenderbuffers(previousDepth)

        val combined = OpenGlHelper.glGenRenderbuffers()
        OpenGlHelper.glBindRenderbuffer(GL_RENDERBUFFER, combined)
        OpenGlHelper.glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH24_STENCIL8, mc.displayWidth, mc.displayHeight)
        OpenGlHelper.glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, combined)
        OpenGlHelper.glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_STENCIL_ATTACHMENT, GL_RENDERBUFFER, combined)

        if (OpenGlHelper.glCheckFramebufferStatus(GL_FRAMEBUFFER) != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE) {
            Oxygen.logger.warn("[Blur] depth-stencil 附件不可用，回滚为普通深度缓冲")
            OpenGlHelper.glDeleteRenderbuffers(combined)
            val depthOnly = OpenGlHelper.glGenRenderbuffers()
            OpenGlHelper.glBindRenderbuffer(GL_RENDERBUFFER, depthOnly)
            OpenGlHelper.glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT24, mc.displayWidth, mc.displayHeight)
            OpenGlHelper.glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, depthOnly)
            main.depthBuffer = depthOnly
            stencilRenderbuffer = -1
            return
        }

        stencilRenderbuffer = combined
        main.depthBuffer = -1
    }

    private fun release() {
        buffers.forEach { runCatching { it.deleteFramebuffer() } }
        buffers.clear()
        scratch?.let { runCatching { it.deleteFramebuffer() } }
        scratch = null
        scene?.let { runCatching { it.deleteFramebuffer() } }
        scene = null
        output = null

        jello?.let { runCatching { it.delete() } }
        down?.let { runCatching { it.delete() } }
        up?.let { runCatching { it.delete() } }
        jello = null
        down = null
        up = null

        sceneValid = false
        contentReady = false
        covered.clear()
        lastFrame = -1L

        if (stencilRenderbuffer > -1) {
            runCatching { OpenGlHelper.glDeleteRenderbuffers(stencilRenderbuffer) }
            stencilRenderbuffer = -1
        }
    }

    private fun saveState() {
        savedBlend = GL11.glIsEnabled(GL11.GL_BLEND)
        savedDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
        savedAlphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST)
        savedCullFace = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        savedLighting = GL11.glIsEnabled(GL11.GL_LIGHTING)
        savedTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
        savedScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
        savedStencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST)
        savedFog = GL11.glIsEnabled(GL11.GL_FOG)
        savedPolygonOffsetFill = GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_FILL)
        savedPolygonOffsetLine = GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_LINE)

        savedDepthMask = true
        savedColorMask.fill(1)
        savedScissorBox.fill(0)
        savedShadeModel = GL11.GL_SMOOTH
        savedPolygonMode[0] = GL11.GL_FILL
        savedPolygonMode[1] = GL11.GL_FILL
        runCatching {
            savedDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)
            savedShadeModel = GL11.glGetInteger(GL11.GL_SHADE_MODEL)
            colorMaskBuffer.clear()
            GL11.glGetInteger(GL11.GL_COLOR_WRITEMASK, colorMaskBuffer)
            for (i in 0..3) {
                savedColorMask[i] = colorMaskBuffer.get(i)
            }
            scissorBuffer.clear()
            GL11.glGetInteger(GL11.GL_SCISSOR_BOX, scissorBuffer)
            for (i in 0..3) {
                savedScissorBox[i] = scissorBuffer.get(i)
            }
            polygonModeBuffer.clear()
            GL11.glGetInteger(GL11.GL_POLYGON_MODE, polygonModeBuffer)
            savedPolygonMode[0] = polygonModeBuffer.get(0)
            savedPolygonMode[1] = polygonModeBuffer.get(1)
        }
    }

    private fun restoreState() {
        resetColor()
        GL11.glDepthMask(savedDepthMask)
        GlStateManager.depthMask(savedDepthMask)
        val mask = savedColorMask
        GL11.glColorMask(mask[0] != 0, mask[1] != 0, mask[2] != 0, mask[3] != 0)
        GlStateManager.colorMask(mask[0] != 0, mask[1] != 0, mask[2] != 0, mask[3] != 0)
        if (savedTexture) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
        if (savedBlend) GlStateManager.enableBlend() else GlStateManager.disableBlend()
        if (savedDepth) GlStateManager.enableDepth() else GlStateManager.disableDepth()
        if (savedAlphaTest) GlStateManager.enableAlpha() else GlStateManager.disableAlpha()
        if (savedCullFace) GlStateManager.enableCull() else GlStateManager.disableCull()
        if (savedLighting) GlStateManager.enableLighting() else GlStateManager.disableLighting()

        if (savedStencil) GL11.glEnable(GL11.GL_STENCIL_TEST) else GL11.glDisable(GL11.GL_STENCIL_TEST)
        GL11.glPolygonMode(GL11.GL_FRONT, savedPolygonMode[0])
        GL11.glPolygonMode(GL11.GL_BACK, savedPolygonMode[1])
        GL11.glShadeModel(savedShadeModel)
        if (savedFog) GlStateManager.enableFog() else GlStateManager.disableFog()
        if (savedPolygonOffsetFill) {
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL)
        } else {
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL)
        }
        if (savedPolygonOffsetLine) {
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_LINE)
        } else {
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_LINE)
        }

        GL11.glScissor(savedScissorBox[0], savedScissorBox[1], savedScissorBox[2], savedScissorBox[3])
        if (savedScissor) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST)
        } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
        }
    }

    private class ShaderProgram(vertexSource: String, fragmentSource: String) {

        val program: Int

        private val locations = HashMap<String, Int>()

        init {
            val fragment = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER)
            val vertex = GL20.glCreateShader(GL20.GL_VERTEX_SHADER)
            GL20.glShaderSource(fragment, fragmentSource)
            GL20.glShaderSource(vertex, vertexSource)
            GL20.glCompileShader(fragment)
            GL20.glCompileShader(vertex)

            if (GL20.glGetShaderi(fragment, GL20.GL_COMPILE_STATUS) != GL11.GL_TRUE
                || GL20.glGetShaderi(vertex, GL20.GL_COMPILE_STATUS) != GL11.GL_TRUE
            ) {
                val log = GL20.glGetShaderInfoLog(fragment, 8192) + GL20.glGetShaderInfoLog(vertex, 8192)
                GL20.glDeleteShader(fragment)
                GL20.glDeleteShader(vertex)
                throw IllegalStateException("模糊着色器编译失败: $log")
            }

            program = GL20.glCreateProgram()
            GL20.glAttachShader(program, fragment)
            GL20.glAttachShader(program, vertex)
            GL20.glLinkProgram(program)
            GL20.glDeleteShader(fragment)
            GL20.glDeleteShader(vertex)

            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
                val log = GL20.glGetProgramInfoLog(program, 8192)
                GL20.glDeleteProgram(program)
                throw IllegalStateException("模糊着色器链接失败: $log")
            }
        }

        fun use() {
            GL20.glUseProgram(program)
        }

        fun stop() {
            GL20.glUseProgram(0)
        }

        fun uniform1i(name: String, value: Int) {
            GL20.glUniform1i(location(name), value)
        }

        fun uniform2f(name: String, x: Float, y: Float) {
            GL20.glUniform2f(location(name), x, y)
        }

        fun uniform1f(name: String, value: Float) {
            GL20.glUniform1f(location(name), value)
        }

        fun delete() {
            GL20.glDeleteProgram(program)
        }

        private fun location(name: String): Int = locations.getOrPut(name) { GL20.glGetUniformLocation(program, name) }
    }

    private fun readShader(name: String): String {
        val path = "/assets/minecraft/Oxygen/shaders/blur/$name"
        val stream = BlurEngine::class.java.getResourceAsStream(path)
            ?: throw IllegalStateException("缺少着色器资源 $path")
        return stream.bufferedReader().use { it.readText() }
    }

    const val DEFAULT_GLOW_COLOR = 0xFFB8D7F0.toInt()

    private const val GLOW_STEPS = 4
}
