package studio.apps.chat.media

import androidx.compose.runtime.Stable
import kotlin.math.roundToLong

internal enum class VoiceRate(
    val label: String,
) {
    NORMAL("1×"),
    QUICK("1.5×"),
    DOUBLE("2×"),
    ;

    fun next(): VoiceRate =
        when (this) {
            NORMAL -> QUICK
            QUICK -> DOUBLE
            DOUBLE -> NORMAL
        }
}

private const val MINUTE = 60L
private const val DIGITS = 2

internal fun voiceTime(seconds: Long): String =
    "${seconds / MINUTE}:${(seconds % MINUTE).toString().padStart(DIGITS, '0')}"

/** Supply a position getter for the selected note only. Neither sampling nor dragging edits the row. */
@Stable
internal class VoicePlayhead(
    durationMs: Long,
    private val readPosition: () -> Long,
    private val seekTo: (Long) -> Unit,
) {
    val duration = durationMs.coerceAtLeast(START)
    val position: Long get() = readPosition().coerceIn(START, duration)

    fun fraction(at: Long = position): Float = if (duration == START) LEFT else at.toFloat() / duration

    fun secondsLeft(at: Long = position): Long {
        val ms = duration - at
        return if (ms == START) START else (ms - ONE) / MILLIS + ONE
    }

    fun seek(
        x: Float,
        width: Float,
    ): Boolean {
        if (duration == START || !width.isFinite() || width <= LEFT || !x.isFinite()) return false
        val ratio = (x.toDouble() / width).coerceIn(LEFT.toDouble(), RIGHT.toDouble())
        seekTo((duration * ratio).roundToLong())
        return true
    }

    private companion object {
        const val START = 0L
        const val ONE = 1L
        const val MILLIS = 1000L
        const val LEFT = 0f
        const val RIGHT = 1f
    }
}

internal object VoiceBars {
    const val BARS = 40
    const val PEAKS = 64
    const val MAX = 255
    private const val MIN = 0
    private const val NEXT = 1

    /** Reduce bins by maximum amplitude so a short transient survives downsampling. */
    fun from(peaks: List<Int>): List<Float>? {
        if (peaks.size != PEAKS || peaks.any { it !in MIN..MAX }) return null
        return List(BARS) { bar ->
            val start = bar * PEAKS / BARS
            val end = (bar + NEXT) * PEAKS / BARS
            var peak = MIN
            for (index in start until end) peak = maxOf(peak, peaks[index])
            peak.toFloat() / MAX
        }
    }
}
