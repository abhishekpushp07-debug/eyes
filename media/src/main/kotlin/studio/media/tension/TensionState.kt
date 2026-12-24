package studio.media.tension

import androidx.compose.runtime.FloatState
import androidx.compose.runtime.mutableFloatStateOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

public enum class Band { CALM, UNEASY, ALERT, PEAK }

/** One monotonic clock drives both the draw value and the gain. No wall time enters story playback. */
public class TensionState(
    private val now: () -> Long,
    private val setGain: (Float) -> Unit = {},
) {
    private val smooth = mutableFloatStateOf(QUIET)
    private val bands = MutableStateFlow(Band.CALM)
    private var from = QUIET
    private var to = QUIET
    private var start = ORIGIN
    private var duration = IMMEDIATE
    public val level: FloatState get() = smooth
    public val band: StateFlow<Band> = bands.asStateFlow()

    public fun reset(opening: Float = QUIET) {
        from = opening.checked()
        to = from
        duration = IMMEDIATE
        bands.value = Band.CALM
        publish(from)
    }

    public fun target(
        level: Float,
        rampMs: Int? = null,
    ) {
        val at = now()
        advance(at)
        val next = level.checked()
        if (next == to && rampMs == null) return
        from = smooth.floatValue
        to = next
        start = at
        duration = (rampMs ?: if (to > from) RISE else FALL).coerceAtLeast(IMMEDIATE)
        if (duration == IMMEDIATE) publish(to)
    }

    /** Returns true only while the caller needs to schedule another frame. */
    public fun tick(): Boolean = advance(now())

    private fun advance(at: Long): Boolean {
        if (smooth.floatValue == to) return false
        val delta = (at - start).coerceAtLeast(ORIGIN)
        if (delta >= duration) {
            publish(to)
            return false
        }
        val t = delta.toFloat() / duration
        val eased = t * t * (CURVE - DOUBLE * t)
        publish(from + (to - from) * eased)
        return true
    }

    private fun publish(value: Float) {
        smooth.floatValue = value
        var step = bands.value.ordinal
        while (step < Band.entries.lastIndex && value >= (step + NEXT) * STEP) step++
        while (step > Band.CALM.ordinal && value < step * STEP - HYSTERESIS) step--
        bands.value = Band.entries[step]
        val audible = ((value - SILENCE) / (FULL - SILENCE)).coerceIn(QUIET, FULL)
        setGain(audible * audible)
    }

    private fun Float.checked(): Float = if (isFinite()) coerceIn(QUIET, FULL) else QUIET

    private companion object {
        const val RISE = 4_000
        const val FALL = 8_000
        const val CURVE = 3f
        const val STEP = 0.25f
        const val HYSTERESIS = 0.05f
        const val SILENCE = 0.15f
    }
}

private const val QUIET = 0f
private const val FULL = 1f
private const val ORIGIN = 0L
private const val IMMEDIATE = 0
private const val NEXT = 1
private const val DOUBLE = 2f
