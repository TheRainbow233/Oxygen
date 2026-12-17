package org.oxygen.gui.clickgui.brisk.elements.mod.menu

import org.oxygen.Oxygen
import org.oxygen.gui.clickgui.brisk.ClickGuiTheme
import org.oxygen.gui.clickgui.brisk.ClickUI
import org.oxygen.gui.clickgui.brisk.elements.mod.UISettings
import org.oxygen.module.setting.NumberValue
import org.oxygen.module.setting.Setting
import org.oxygen.utils.render.RenderUtil
import net.minecraft.util.MathHelper
import java.math.BigDecimal
import java.util.*
import kotlin.math.abs
import kotlin.math.max

class UISlider(parent: ClickUI, setting: Setting<*>) : UISettings(parent, setting) {
    private var dragging = false

    private val set: NumberValue = setting.getNumberValue()!!
    private val width = 100
    private var animationX: Double
    private var y = 0
    private var x = 0

    init {
        this.animationX = getPercent(this.set) * this.width
    }

    override fun draw(x: Int, y: Float, mouseX: Int): Float {
        this.y = (y + 18).toInt()
        this.x = x

        if (this.dragging) {
            this.set.value = valueAtMouse(this.set, this.x, this.width, mouseX)
        }

        val name = this.set.name + " " + format(this.set, this.set.value)
        Oxygen.fontmanager.font(15)
            .drawString(name, x.toFloat(), y.toInt().toFloat(), ClickGuiTheme.settingLabel)

        RenderUtil.drawLine(
            this.x.toDouble(),
            this.y.toDouble(),
            (this.x + this.width).toDouble(),
            this.y.toDouble(),
            3,
            ClickGuiTheme.sliderTrack
        )
        val target: Double = getPercent(this.set) * this.width
        this.animationX = RenderUtil.getAnimationState(this.animationX, target, abs(target - this.animationX) * 5)
        RenderUtil.drawLine(
            this.x.toDouble(),
            this.y.toDouble(),
            this.x + this.animationX,
            this.y.toDouble(),
            3,
            ClickGuiTheme.sliderFilled
        )
        RenderUtil.circle(
            (this.x + this.animationX).toFloat(),
            this.y.toFloat(),
            if (this.dragging) 1.5f else 2f,
            ClickGuiTheme.sliderKnob
        )
        return this.y.toFloat()
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int): Boolean {
        if (mouseButton == 0 && this.isHovered(mouseX, mouseY)) {
            this.dragging = true
            this.set.value = valueAtMouse(this.set, this.x, this.width, mouseX)
            return true
        }
        return false
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        this.dragging = false
    }

    private fun isHovered(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= this.x - 2 && mouseX <= this.x + this.width + 2 && mouseY >= this.y - CLICK_TOLERANCE && mouseY <= this.y + CLICK_TOLERANCE
    }

    companion object {
        private const val CLICK_TOLERANCE = 6

        fun getPercent(set: NumberValue): Double {
            val range = set.maxValue - set.minValue
            if (range <= 0) {
                return 0.0
            }
            return MathHelper.clamp_double((set.value - set.minValue) / range, 0.0, 1.0)
        }

        fun valueAtMouse(set: NumberValue, trackX: Int, width: Int, mouseX: Int): Double {
            val percent = MathHelper.clamp_double((mouseX - trackX) / width.toDouble(), 0.0, 1.0)
            return snap(set, set.minValue + percent * (set.maxValue - set.minValue))
        }

        fun snap(set: NumberValue, value: Double): Double {
            val min = set.minValue
            val max = set.maxValue
            val step = set.step
            val v = MathHelper.clamp_double(value, min, max)
            if (step <= 0) {
                return v
            }
            val k = Math.round(v / step)
            val snapped = BigDecimal.valueOf(step).multiply(BigDecimal.valueOf(k)).toDouble()
            return MathHelper.clamp_double(snapped, min, max)
        }

        fun format(set: NumberValue, value: Double): String {
            val stepScale = max(0, BigDecimal.valueOf(set.step).stripTrailingZeros().scale())
            val valueScale = max(0, BigDecimal.valueOf(value).stripTrailingZeros().scale())
            val scale = max(stepScale, valueScale)
            return String.format(Locale.ROOT, "%." + scale + "f", value)
        }
    }
}
