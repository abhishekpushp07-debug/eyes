package studio.ui.kit.color

import kotlin.math.pow

/** Opaque, already-composited sRGB samples expressed as 0xRRGGBB. */
object ContrastCheck {
    enum class Use(val minimum: Double) { Body(4.5), Large(3.0), Boundary(3.0) }

    private fun linear(byte: Int): Double {
        val channel = byte / 255.0
        return if (channel <= 0.04045) channel / 12.92
        else ((channel + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(rgb: Int): Double {
        require(rgb in 0..0xffffff) { "Composite alpha before calculating contrast" }
        return 0.2126 * linear(rgb shr 16) +
            0.7152 * linear((rgb shr 8) and 255) +
            0.0722 * linear(rgb and 255)
    }

    fun ratio(foreground: Int, background: Int): Double {
        val a = luminance(foreground)
        val b = luminance(background)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    fun passes(foreground: Int, background: Int, use: Use, highContrast: Boolean = false): Boolean {
        val minimum = if (highContrast) 7.0 else use.minimum
        return ratio(foreground, background) >= minimum
    }
}
