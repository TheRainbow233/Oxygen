package org.oxygen.utils.render

import org.oxygen.Oxygen
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.shader.Framebuffer
import net.minecraft.entity.Entity
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL14
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GL30

object GlowEspRenderer {

    private val mc: Minecraft get() = Minecraft.getMinecraft()

    private const val SHADER_DIR = "/assets/minecraft/oxygen/shaders/glow/"
    private const val GL_CLAMP_TO_EDGE = 33071

    private var mask: Framebuffer? = null
    private var shader: ShaderProgram? = null
    private var unavailable = false
    private var maskChecked = false
    private var lastW = 0
    private var lastH = 0

    @JvmStatic
    fun isAvailable(): Boolean = !unavailable && OpenGlHelper.shadersSupported

    @JvmStatic
    fun renderGlow(
        entities: List<Entity>,
        partialTicks: Float,
        rgb: Int,
        radius: Float,
        opacity: Float
    ): Boolean {
        if (!isAvailable() || entities.isEmpty()) return false
        val w = mc.displayWidth
        val h = mc.displayHeight
        if (w <= 0 || h <= 0) return false

        val state = SavedState.capture()
        try {
            if (!ensureReady(w, h)) {
                return false
            }

            captureMask(entities, partialTicks, w, h)

            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, state.framebuffer)
            GL11.glViewport(
                state.viewport[0], state.viewport[1],
                state.viewport[2], state.viewport[3]
            )

            val scaledW = ScaledResolution(mc).scaledWidth.coerceAtLeast(1)
            val scale = w.toFloat() / scaledW.toFloat()
            composite(rgb, radius * scale, opacity.coerceIn(0f, 1f), w, h)
            return true
        } catch (t: Throwable) {
            Oxygen.logger.error("[GlowESP] 外发光渲染失败，已停用", t)
            unavailable = true
            releaseResources()
            return false
        } finally {
            state.restore()
        }
    }

    private fun captureMask(entities: List<Entity>, partialTicks: Float, w: Int, h: Int) {
        val fb = mask!!
        val rm = mc.renderManager
        val prevActive = OutlineRenderer.active
        val prevColor = OutlineRenderer.activeColor
        val prevShadow = rm.isRenderShadow

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fb.framebufferObject)
        GL11.glViewport(0, 0, w, h)
        GL11.glDisable(GL11.GL_SCISSOR_TEST)
        GlStateManager.colorMask(true, true, true, true)
        GlStateManager.clearColor(0f, 0f, 0f, 0f)
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT)

        try {
            GlStateManager.disableDepth()
            GlStateManager.disableBlend()
            GlStateManager.disableLighting()
            GlStateManager.disableAlpha()
            GlStateManager.disableCull()
            GlStateManager.depthMask(false)
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit)
            GlStateManager.disableTexture2D()
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            GlStateManager.disableTexture2D()
            GlStateManager.color(1f, 1f, 1f, 1f)

            OutlineRenderer.active = true
            OutlineRenderer.activeColor = 0xFFFFFFFF.toInt()
            rm.setRenderOutlines(true)
            rm.setRenderShadow(false)
            for (e in entities) {
                OutlineRenderer.activeColor = 0xFFFFFFFF.toInt()
                rm.renderEntitySimple(e, partialTicks)
            }
        } finally {
            OutlineRenderer.active = prevActive
            OutlineRenderer.activeColor = prevColor
            rm.setRenderOutlines(false)
            rm.setRenderShadow(prevShadow)
        }

        if (!maskChecked) {
            maskChecked = true
            diagnoseMask(w, h)
        }
    }

    private fun diagnoseMask(w: Int, h: Int) {
        try {
            val buf = BufferUtils.createByteBuffer(w * h * 4)
            GL11.glReadPixels(0, 0, w, h, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf)
            val size = w * h * 4
            var max = 0
            var i = 3
            while (i < size) {
                val v = buf.get(i).toInt() and 0xFF
                if (v > max) max = v
                i += 4 * 97
            }
            Oxygen.logger.info("[GlowESP] 蒙版抽样最大A=$max（0=捕获失败，>0=正常）")
        } catch (t: Throwable) {
            Oxygen.logger.warn("[GlowESP] 蒙版自检失败：${t.message}")
        }
    }

    private fun composite(rgb: Int, radiusPx: Float, opacity: Float, w: Int, h: Int) {
        val projBuf = BufferUtils.createFloatBuffer(16)
        val mvBuf = BufferUtils.createFloatBuffer(16)
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projBuf)
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, mvBuf)
        val prevProgram = getInt(GL20.GL_CURRENT_PROGRAM)
        try {
            GL11.glMatrixMode(GL11.GL_PROJECTION)
            GL11.glLoadIdentity()
            GL11.glOrtho(0.0, 1.0, 1.0, 0.0, -1.0, 1.0)
            GL11.glMatrixMode(GL11.GL_MODELVIEW)
            GL11.glLoadIdentity()

            GlStateManager.disableDepth()
            GlStateManager.depthMask(false)
            GlStateManager.disableLighting()
            GlStateManager.disableCull()
            GlStateManager.disableAlpha()
            GlStateManager.enableBlend()
            GlStateManager.tryBlendFuncSeparate(
                GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ZERO
            )
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            GlStateManager.enableTexture2D()
            GlStateManager.color(1f, 1f, 1f, 1f)

            val sh = shader!!
            sh.use()
            sh.uniform1i("mask", 0)
            sh.uniform2f("iResolution", w.toFloat(), h.toFloat())
            sh.uniform2f("texel", 1f / w.toFloat(), 1f / h.toFloat())
            sh.uniform3f(
                "tint",
                ((rgb shr 16) and 0xFF) / 255f,
                ((rgb shr 8) and 0xFF) / 255f,
                (rgb and 0xFF) / 255f
            )
            sh.uniform1f("radius", radiusPx)
            sh.uniform1f("opacity", opacity)
            GlStateManager.bindTexture(mask!!.framebufferTexture)

            GL11.glBegin(GL11.GL_QUADS)
            GL11.glTexCoord2f(0f, 0f); GL11.glVertex2f(0f, 0f)
            GL11.glTexCoord2f(1f, 0f); GL11.glVertex2f(1f, 0f)
            GL11.glTexCoord2f(1f, 1f); GL11.glVertex2f(1f, 1f)
            GL11.glTexCoord2f(0f, 1f); GL11.glVertex2f(0f, 1f)
            GL11.glEnd()

            GlStateManager.bindTexture(0)
        } finally {
            GL20.glUseProgram(prevProgram)
            projBuf.clear()
            mvBuf.clear()
            GL11.glMatrixMode(GL11.GL_PROJECTION)
            GL11.glLoadMatrix(projBuf)
            GL11.glMatrixMode(GL11.GL_MODELVIEW)
            GL11.glLoadMatrix(mvBuf)
        }
    }

    private fun ensureReady(w: Int, h: Int): Boolean {
        if (unavailable) return false
        val fb = mask
        if (shader != null && fb != null && lastW == w && lastH == h
            && fb.framebufferWidth == w && fb.framebufferHeight == h
        ) {
            return true
        }
        return init(w, h)
    }

    private fun init(w: Int, h: Int): Boolean {
        if (unavailable) return false
        releaseResources()
        return try {
            shader = ShaderProgram(readShader("overlay.vsh"), readShader("entity_glow.fsh"))
            val fb = Framebuffer(w, h, false)
            fb.setFramebufferFilter(GL11.GL_NEAREST)
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit)
            GlStateManager.bindTexture(fb.framebufferTexture)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
            GlStateManager.bindTexture(0)
            mask = fb
            lastW = w
            lastH = h
            maskChecked = false
            Oxygen.logger.info("[GlowESP] 已初始化：${w}x${h}")
            true
        } catch (t: Throwable) {
            Oxygen.logger.error("[GlowESP] 初始化失败，外发光已停用", t)
            releaseResources()
            unavailable = true
            false
        }
    }

    private fun releaseResources() {
        mask?.let { runCatching { it.deleteFramebuffer() } }
        mask = null
        shader?.let { runCatching { it.delete() } }
        shader = null
        lastW = 0
        lastH = 0
        maskChecked = false
    }

    private fun readShader(name: String): String {
        val path = "$SHADER_DIR$name"
        val stream = GlowEspRenderer::class.java.getResourceAsStream(path)
            ?: throw IllegalStateException("缺少着色器资源 $path")
        return stream.bufferedReader().use { it.readText() }
    }

    private class SavedState {
        var framebuffer = 0
        val viewport = IntArray(4)
        var activeTexture = 0
        var scissor = false
        var program = 0

        var texEnabledDefault = false
        var texEnabledLightmap = false
        var texBindingDefault = 0
        var texBindingLightmap = 0

        var blend = false
        var blendSrcRgb = 0
        var blendDstRgb = 0
        var blendSrcAlpha = 0
        var blendDstAlpha = 0
        var depth = false
        var depthMask = true
        var alpha = false
        var lighting = false
        var colorMaterial = false
        var cull = false
        var rescaleNormal = false
        var normalize = false
        var fog = false
        var shadeModel = 0
        val colorMask = BooleanArray(4)
        val clearColor = FloatArray(4)
        val color = FloatArray(4)

        fun restore() {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer)
            GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3])
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST) else GL11.glDisable(GL11.GL_SCISSOR_TEST)
            GL20.glUseProgram(program)

            GlStateManager.color(color[0], color[1], color[2], color[3])
            GlStateManager.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3])
            GlStateManager.shadeModel(shadeModel)

            GlStateManager.tryBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha)
            if (blend) GlStateManager.enableBlend() else GlStateManager.disableBlend()
            if (depth) GlStateManager.enableDepth() else GlStateManager.disableDepth()
            GlStateManager.depthMask(depthMask)
            if (alpha) GlStateManager.enableAlpha() else GlStateManager.disableAlpha()
            if (lighting) GlStateManager.enableLighting() else GlStateManager.disableLighting()
            if (colorMaterial) GlStateManager.enableColorMaterial() else GlStateManager.disableColorMaterial()
            if (cull) GlStateManager.enableCull() else GlStateManager.disableCull()
            if (rescaleNormal) GlStateManager.enableRescaleNormal() else GlStateManager.disableRescaleNormal()
            if (normalize) GlStateManager.enableNormalize() else GlStateManager.disableNormalize()
            if (fog) GlStateManager.enableFog() else GlStateManager.disableFog()
            GlStateManager.colorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3])

            restoreTextureUnit(OpenGlHelper.defaultTexUnit, texEnabledDefault, texBindingDefault)
            restoreTextureUnit(OpenGlHelper.lightmapTexUnit, texEnabledLightmap, texBindingLightmap)
            activateUnit(activeTexture)
        }

        companion object {
            fun capture(): SavedState {
                val s = SavedState()
                s.framebuffer = getInt(GL30.GL_FRAMEBUFFER_BINDING)
                val ibuf = BufferUtils.createIntBuffer(16)
                GL11.glGetInteger(GL11.GL_VIEWPORT, ibuf)
                for (i in 0..3) s.viewport[i] = ibuf.get(i)
                s.activeTexture = getInt(GL13.GL_ACTIVE_TEXTURE)
                s.scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
                s.program = getInt(GL20.GL_CURRENT_PROGRAM)

                activateUnit(OpenGlHelper.defaultTexUnit)
                s.texEnabledDefault = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
                s.texBindingDefault = getInt(GL11.GL_TEXTURE_BINDING_2D)
                activateUnit(OpenGlHelper.lightmapTexUnit)
                s.texEnabledLightmap = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
                s.texBindingLightmap = getInt(GL11.GL_TEXTURE_BINDING_2D)
                activateUnit(s.activeTexture)

                s.blend = GL11.glIsEnabled(GL11.GL_BLEND)
                s.depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
                s.alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST)
                s.lighting = GL11.glIsEnabled(GL11.GL_LIGHTING)
                s.colorMaterial = GL11.glIsEnabled(GL11.GL_COLOR_MATERIAL)
                s.cull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
                s.rescaleNormal = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL)
                s.normalize = GL11.glIsEnabled(GL11.GL_NORMALIZE)
                s.fog = GL11.glIsEnabled(GL11.GL_FOG)
                s.depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)

                s.blendSrcRgb = getInt(GL14.GL_BLEND_SRC_RGB)
                s.blendDstRgb = getInt(GL14.GL_BLEND_DST_RGB)
                s.blendSrcAlpha = getInt(GL14.GL_BLEND_SRC_ALPHA)
                s.blendDstAlpha = getInt(GL14.GL_BLEND_DST_ALPHA)

                val ibuf2 = BufferUtils.createIntBuffer(16)
                GL11.glGetInteger(GL11.GL_COLOR_WRITEMASK, ibuf2)
                for (i in 0..3) s.colorMask[i] = ibuf2.get(i) != 0

                s.shadeModel = getInt(GL11.GL_SHADE_MODEL)
                val fbuf = BufferUtils.createFloatBuffer(16)
                GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, fbuf)
                for (i in 0..3) s.clearColor[i] = fbuf.get(i)
                fbuf.clear()
                GL11.glGetFloat(GL11.GL_CURRENT_COLOR, fbuf)
                for (i in 0..3) s.color[i] = fbuf.get(i)

                return s
            }
        }
    }

    private fun getInt(name: Int): Int {
        val buf = BufferUtils.createIntBuffer(16)
        GL11.glGetInteger(name, buf)
        return buf.get(0)
    }

    private fun activateUnit(unit: Int) {
        GL13.glActiveTexture(unit)
        GlStateManager.setActiveTexture(unit)
    }

    private fun restoreTextureUnit(unit: Int, enabled: Boolean, binding: Int) {
        activateUnit(unit)
        if (enabled) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
        GlStateManager.bindTexture(0)
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, binding)
        GlStateManager.bindTexture(binding)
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
                throw IllegalStateException("外发光着色器编译失败: $log")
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
                throw IllegalStateException("外发光着色器链接失败: $log")
            }
        }

        fun use() = GL20.glUseProgram(program)

        fun stop() = GL20.glUseProgram(0)

        fun uniform1i(name: String, value: Int) = GL20.glUniform1i(location(name), value)

        fun uniform1f(name: String, value: Float) = GL20.glUniform1f(location(name), value)

        fun uniform2f(name: String, x: Float, y: Float) = GL20.glUniform2f(location(name), x, y)

        fun uniform3f(name: String, x: Float, y: Float, z: Float) = GL20.glUniform3f(location(name), x, y, z)

        fun delete() = GL20.glDeleteProgram(program)

        private fun location(name: String): Int = locations.getOrPut(name) { GL20.glGetUniformLocation(program, name) }
    }
}
