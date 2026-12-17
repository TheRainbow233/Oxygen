package org.oxygen.utils.keystrokes

import java.awt.Color

class RainbowUtils {
    private var hue = 0.0f
    private var hue2 = 0.0f

    fun getColorValue(saturation: Float, brightness: Float, value: Float): Color {
        if (this.hue > 255.0f) {
            this.hue = 0.0f
        }
        val color = Color.getHSBColor(this.hue2 / 255.0f, saturation, brightness)
        this.hue2 += value
        return color
    }

    fun reset() {
        this.hue = 0.0f
    }

    fun addValue(value: Float) {
        this.hue += value
        this.hue2 = this.hue
    }
}
