package org.oxygen.utils.render

import java.awt.Color
import kotlin.math.max

enum class ColorUtils(val color: Int) {
    BLACK(-16711423),
    BLUE(-12028161),
    DARKBLUE(-12621684),
    GREEN(-9830551),
    DARKGREEN(-9320847),
    WHITE(-65794),
    AQUA(-7820064),
    DARKAQUA(-12621684),
    GREY(-9868951),
    DARKGREY(-14342875),
    RED(-65536),
    DARKRED(-8388608),
    ORANGE(-29696),
    DARKORANGE(-2263808),
    YELLOW(-256),
    DARKYELLOW(-2702025),
    MAGENTA(-18751),
    AZURE(-10040065),
    SILVER(-4340793),
    DARK_GREY(-8418163),
    DARKMAGENTA(-2252579),
    N_DARKGREY(-11579569);

    companion object {
        val defaultColors = linkedMapOf(
            "White" to Color(255, 255, 255),
            "Blue" to Color(120, 180, 255),
            "Purple" to Color(183, 156, 255),
            "Red" to Color(255, 138, 138),
            "Green" to Color(155, 232, 176),
            "Custom" to Color.WHITE
        )

        fun getColor(color: Color): Int {
            return getColor(color.red, color.green, color.blue, color.alpha)
        }

        fun getColor(brightness: Int): Int {
            return getColor(brightness, brightness, brightness, 255)
        }

        fun getColor(brightness: Int, alpha: Int): Int {
            return getColor(brightness, brightness, brightness, alpha)
        }

        fun getColor(red: Int, green: Int, blue: Int): Int {
            return getColor(red, green, blue, 255)
        }

        fun getColor(red: Int, green: Int, blue: Int, alpha: Int): Int {
            val color: Byte = 0
            var color1 = color.toInt() or (alpha shl 24)
            color1 = color1 or (red shl 16)
            color1 = color1 or (green shl 8)
            color1 = color1 or blue
            return color1
        }

        fun blendColours(colours: IntArray, progress: Double): Int {
            val size = colours.size
            if (progress == 1.0) return colours[0]
            else if (progress == 0.0) return colours[size - 1]
            val mulProgress = max(0.0, (1 - progress) * (size - 1))
            val index = mulProgress.toInt()
            return fadeBetween(colours[index], colours[index + 1], mulProgress - index)
        }

        @JvmOverloads
        fun fadeBetween(startColour: Int, endColour: Int, progress: Double = 0.0): Int {
            var progress = progress
            if (progress > 1) progress = 1 - progress % 1
            return fadeTo(startColour, endColour, progress)
        }

        fun fadeTo(startColour: Int, endColour: Int, progress: Double): Int {
            val invert = 1.0 - progress
            val r = ((startColour shr 16 and 0xFF) * invert +
                    (endColour shr 16 and 0xFF) * progress).toInt()
            val g = ((startColour shr 8 and 0xFF) * invert +
                    (endColour shr 8 and 0xFF) * progress).toInt()
            val b = ((startColour and 0xFF) * invert +
                    (endColour and 0xFF) * progress).toInt()
            val a = ((startColour shr 24 and 0xFF) * invert +
                    (endColour shr 24 and 0xFF) * progress).toInt()
            return ((a and 0xFF) shl 24) or
                    ((r and 0xFF) shl 16) or
                    ((g and 0xFF) shl 8) or
                    (b and 0xFF)
        }
    }
}
