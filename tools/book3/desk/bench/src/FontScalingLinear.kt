package androidx.compose.ui.unit

/**
 * Takes the place of the desktop's own interface, first on the class path of every desk test. Since Android 14 large print grows
 * small letters by the full step and headlines by less; the desktop grows all alike. The two large steps of a shot are Android's.
 */
public interface FontScalingLinear {
    public val fontScale: Float

    public fun Dp.toSp(): TextUnit = grown(fontScale)?.let { along(value, it, steps).sp } ?: (value / fontScale).sp

    public fun TextUnit.toDp(): Dp {
        check(isSp) { "Only Sp can convert to Px" }
        return Dp(grown(fontScale)?.let { along(value, steps, it) } ?: (value * fontScale))
    }
}

private val steps = floatArrayOf(0f, 8f, 10f, 12f, 14f, 18f, 20f, 24f, 30f, 100f)
private val large = floatArrayOf(0f, 10.4f, 13f, 15.6f, 18.8f, 21.6f, 23.6f, 26.4f, 30f, 100f)
private val largest = floatArrayOf(0f, 12f, 15f, 18f, 22f, 24f, 26f, 28f, 30f, 100f)

private fun grown(scale: Float) = if (scale == 1.3f) large else if (scale == 1.5f) largest else null

private fun along(value: Float, from: FloatArray, to: FloatArray): Float {
    if (value <= 0f || value > from.last()) return value
    val next = from.indexOfFirst { it >= value }
    return to[next - 1] + (value - from[next - 1]) / (from[next] - from[next - 1]) * (to[next] - to[next - 1])
}
