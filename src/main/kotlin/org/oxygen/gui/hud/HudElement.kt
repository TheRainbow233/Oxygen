package org.oxygen.gui.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import kotlin.math.max

abstract class HudElement(
    val id: String,
    val displayName: String,
    x: Float = 0f,
    y: Float = 0f
) {
    enum class AnchorH { Left, Center, Right }
    enum class AnchorV { Top, Center, Bottom }

    val mc: Minecraft by lazy { Minecraft.getMinecraft() }

    var x = 0f
        private set
    var y = 0f
        private set

    var horizontalAnchor = AnchorH.Left
        private set
    var verticalAnchor = AnchorV.Top
        private set

    var anchorX = 0f
        private set
    var anchorY = 0f
        private set

    var visible = true

    var width = 0f
        protected set
    var height = 0f
        protected set

    var placed = false
        private set

    abstract fun render(sr: ScaledResolution): Boolean

    fun placeDefault(x: Float, y: Float, sr: ScaledResolution) =
        placeDefault(x, y, sr.scaledWidth.toFloat(), sr.scaledHeight.toFloat())

    fun placeDefault(x: Float, y: Float, screenW: Float, screenH: Float) {
        applyPosition(x, y, screenW, screenH, resolveAnchor = true)
        placed = true
    }

    internal fun applyLayout(
        horizontalAnchor: AnchorH,
        verticalAnchor: AnchorV,
        anchorX: Float,
        anchorY: Float
    ) {
        this.horizontalAnchor = horizontalAnchor
        this.verticalAnchor = verticalAnchor
        this.anchorX = anchorX
        this.anchorY = anchorY
        placed = true
    }

    fun updatePosition(sr: ScaledResolution) =
        updatePosition(sr.scaledWidth.toFloat(), sr.scaledHeight.toFloat())

    fun updatePosition(screenW: Float, screenH: Float) {
        if (!placed) {
            return
        }
        x = renderX(screenW).coerceIn(0f, max(0f, screenW - width))
        y = renderY(screenH).coerceIn(0f, max(0f, screenH - height))
    }

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + width && py >= y && py <= y + height

    fun moveTo(nx: Float, ny: Float, screenW: Float, screenH: Float) {
        applyPosition(nx, ny, screenW, screenH, resolveAnchor = true)
        placed = true
    }

    private fun renderX(screenW: Float): Float = when (horizontalAnchor) {
        AnchorH.Left -> anchorX
        AnchorH.Center -> screenW / 2f - width / 2f + anchorX
        AnchorH.Right -> screenW - width + anchorX
    }

    private fun renderY(screenH: Float): Float = when (verticalAnchor) {
        AnchorV.Top -> anchorY
        AnchorV.Center -> screenH / 2f - height / 2f + anchorY
        AnchorV.Bottom -> screenH - height + anchorY
    }

    private fun applyPosition(
        nx: Float,
        ny: Float,
        screenW: Float,
        screenH: Float,
        resolveAnchor: Boolean
    ) {
        val clampedX = nx.coerceIn(0f, max(0f, screenW - width))
        val clampedY = ny.coerceIn(0f, max(0f, screenH - height))
        if (resolveAnchor) {
            horizontalAnchor = resolveHorizontal(clampedX, screenW)
            verticalAnchor = resolveVertical(clampedY, screenH)
            anchorX = toAnchorX(horizontalAnchor, clampedX, screenW)
            anchorY = toAnchorY(verticalAnchor, clampedY, screenH)
        }
        x = clampedX
        y = clampedY
    }

    private fun resolveHorizontal(renderX: Float, screenW: Float): AnchorH {
        val splitLeft = screenW / 3f
        val splitRight = splitLeft * 2f
        val left = renderX <= splitLeft
        val right = renderX + width >= splitRight
        if ((left && right) || (!left && !right)) {
            return AnchorH.Center
        }
        return if (left) AnchorH.Left else AnchorH.Right
    }

    private fun resolveVertical(renderY: Float, screenH: Float): AnchorV {
        val splitTop = screenH / 3f
        val splitBottom = splitTop * 2f
        val top = renderY <= splitTop
        val bottom = renderY + height >= splitBottom
        if ((top && bottom) || (!top && !bottom)) {
            return AnchorV.Center
        }
        return if (top) AnchorV.Top else AnchorV.Bottom
    }

    private fun toAnchorX(anchor: AnchorH, renderX: Float, screenW: Float): Float = when (anchor) {
        AnchorH.Left -> renderX
        AnchorH.Center -> renderX + width / 2f - screenW / 2f
        AnchorH.Right -> renderX + width - screenW
    }

    private fun toAnchorY(anchor: AnchorV, renderY: Float, screenH: Float): Float = when (anchor) {
        AnchorV.Top -> renderY
        AnchorV.Center -> renderY + height / 2f - screenH / 2f
        AnchorV.Bottom -> renderY + height - screenH
    }

    protected fun setSize(w: Float, h: Float) {
        width = w
        height = h
    }
}
