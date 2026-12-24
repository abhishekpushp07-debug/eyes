package studio.media.audio

internal enum class Bus { UI, CLIP, AMBIENT, TENSION }

private const val INITIAL_MS = 0L
internal const val SILENT = 0f
internal const val UNITY = 1f
internal const val MIX_RAMP_MS = 120
internal const val BED_FADE_MS = 1500

internal fun Float.normalizedGain(): Float = if (isFinite()) coerceIn(SILENT, UNITY) else SILENT

/** Retarget from the interpolated position so interrupted ramps remain continuous. */
internal class GainRamp(
    initial: Float = UNITY,
) {
    private var from = initial.normalizedGain()
    private var to = from
    private var start = INITIAL_MS
    private var duration = MIX_RAMP_MS

    /** Apply persisted settings before the first output exists. Audible changes use target instead. */
    fun initialize(gain: Float) {
        from = gain.normalizedGain()
        to = from
        start = INITIAL_MS
    }

    fun target(
        gain: Float,
        nowMs: Long,
        rampMs: Int = MIX_RAMP_MS,
    ) {
        val next = gain.normalizedGain()
        if (next == to) return
        from = at(nowMs)
        to = next
        start = nowMs
        duration = rampMs
    }

    fun at(nowMs: Long): Float {
        val elapsed = nowMs - start
        if (elapsed >= duration) return to
        if (nowMs <= start) return from
        return from + (to - from) * (elapsed.toFloat() / duration)
    }
}
