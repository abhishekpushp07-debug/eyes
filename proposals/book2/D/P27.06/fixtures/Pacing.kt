package studio.engine.director

import kotlin.math.roundToLong

// Standalone test double for the scale operation and defaults at 5318a2b.
internal enum class Pace { NORMAL, FAST, INSTANT }

internal class PacingMath(
    private val fastTypingMultiplier: Double = 0.55,
    private val fastMultiplier: Double = 0.45,
) {
    fun scale(ms: Long, pace: Pace, typing: Boolean = false): Long = when (pace) {
        Pace.NORMAL -> ms
        Pace.FAST -> (ms * if (typing) fastTypingMultiplier else fastMultiplier).roundToLong()
        Pace.INSTANT -> 0L
    }
}
