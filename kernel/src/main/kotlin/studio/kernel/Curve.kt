package studio.kernel

import kotlin.math.ln1p
import kotlin.math.roundToLong

public object Curve {
    public fun clamp(
        value: Double,
        low: Double,
        high: Double,
    ): Double = value.coerceIn(low, high)

    public fun lerp(
        start: Double,
        end: Double,
        fraction: Double,
    ): Double = start + (end - start) * fraction

    public fun inverseLerp(
        start: Double,
        end: Double,
        value: Double,
    ): Double = if (start == end) ZERO else (value - start) / (end - start)

    public fun remap(
        value: Double,
        fromStart: Double,
        fromEnd: Double,
        toStart: Double,
        toEnd: Double,
    ): Double = lerp(toStart, toEnd, inverseLerp(fromStart, fromEnd, value))

    public fun smoothstep(
        start: Double,
        end: Double,
        value: Double,
    ): Double {
        val t = clamp(inverseLerp(start, end, value), ZERO, ONE)
        return t * t * (CUBIC_BASE - CUBIC_SLOPE * t)
    }

    /** Scale is the number of real milliseconds per natural-log unit of story time. */
    public fun compressGap(
        storyMinutes: Long,
        floorMs: Long,
        ceilMs: Long,
        scale: Double,
    ): Long {
        require(floorMs >= NO_GAP && floorMs <= ceilMs && scale.isFinite() && scale >= ZERO)
        if (storyMinutes <= NO_GAP) return floorMs
        val extra = (ln1p(storyMinutes.toDouble()) * scale).roundToLong()
        return floorMs + minOf(extra, ceilMs - floorMs)
    }

    private const val ZERO = 0.0
    private const val ONE = 1.0
    private const val CUBIC_BASE = 3.0
    private const val CUBIC_SLOPE = 2.0
    private const val NO_GAP = 0L
}
