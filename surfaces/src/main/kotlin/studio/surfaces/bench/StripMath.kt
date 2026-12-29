package studio.surfaces.bench

import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundSide
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * A recording laid along a line at one scale: the strip under the finger, or the small map of the whole. Its picture is
 * folded into rows. Each row is one piece, and a fold lies on one whole pixel that both its rows share.
 */
internal class Tape(
    private val pxPerMs: Double,
    val lengthMs: Long,
) {
    val lastRow: Int = ((lengthMs - NEXT).coerceAtLeast(START) / ROW_MS).toInt()

    fun px(ms: Long): Float = (ms * pxPerMs).toFloat()

    fun ms(px: Float): Long = (px / pxPerMs).roundToLong().coerceIn(START, lengthMs)

    /** The strip follows the finger: pulled to the left, a later moment comes under the line. */
    fun pulled(
        atMs: Double,
        px: Float,
    ): Double = (atMs - px / pxPerMs).coerceIn(START.toDouble(), lengthMs.toDouble())

    fun rowAt(px: Float): Int = (px / (ROW_MS * pxPerMs)).toInt().coerceIn(FIRST, lastRow)

    fun left(row: Int): Int = (row * ROW_MS * pxPerMs).roundToInt()

    fun width(row: Int): Int = left(row + NEXT) - left(row)

    fun glide(
        fromMs: Long,
        pxPerSecond: Float,
    ): Glide = Glide(fromMs, (-pxPerSecond / (SECOND_MS * pxPerMs)).toFloat(), lengthMs)

    companion object {
        const val ROW_COLUMNS: Int = 2000
        const val ROW_HIGH: Int = 128
        private const val ROW_MS = ROW_COLUMNS.toLong() * SoundBench.FRAME_MS
        private const val DP_PER_SECOND = 48.0

        fun strip(
            density: Float,
            lengthMs: Long,
        ): Tape = Tape(DP_PER_SECOND * density / SECOND_MS, lengthMs)

        fun map(
            widthPx: Float,
            lengthMs: Long,
        ): Tape = Tape(widthPx.toDouble() / lengthMs, lengthMs)
    }
}

/** A strip that is let go runs out by itself: as fast as the finger first, then slower, and never past an end. */
internal class Glide(
    private val fromMs: Long,
    private val speed: Float,
    private val lengthMs: Long,
) {
    private val end = if (speed < ORIGIN) START else lengthMs
    private val runMs = if (abs(speed) <= STILL) ORIGIN else ln(abs(speed) / STILL) / DRAG

    fun at(elapsedMs: Float): Long {
        val way = speed / DRAG * (WHOLE - exp(-DRAG * elapsedMs))
        return (fromMs + way).roundToLong().coerceIn(START, lengthMs)
    }

    fun over(elapsedMs: Float): Boolean = elapsedMs >= runMs || at(elapsedMs) == end

    private companion object {
        /** What the lists of the phone lose of their speed in a millisecond, and the speed at which an eye sees rest. */
        const val DRAG = 0.0042f
        const val STILL = 0.1f
    }
}

/** A stretch in which somebody speaks, and with it hides what lies behind the voice. */
internal data class Stretch(
    val fromMs: Long,
    val toMs: Long,
    val side: SoundSide,
)

/** An ear needs this long to come free of a voice. A shorter pause is no pause, and the fog over it stays closed. */
internal const val FREE_MS: Long = 120L

internal fun SoundBench.stretches(): List<Stretch> {
    val found = mutableListOf<Stretch>()
    for (mark in marks.sortedBy { it.fromMs }) {
        if (layer(mark)?.kind != LayerKind.VOICE) continue
        val side = side(mark)
        val before = found.indexOfLast { it.side == side }
        val last = found.getOrNull(before)
        if (last == null || mark.fromMs - last.toMs >= FREE_MS + FREE_MS) {
            found += Stretch(mark.fromMs, mark.toMs, side)
        } else {
            found[before] = last.copy(toMs = maxOf(last.toMs, mark.toMs))
        }
    }
    return found
}

/** The numbers that need no reason, for the whole bench. */
internal const val START: Long = 0L
internal const val ORIGIN: Float = 0f
internal const val WHOLE: Float = 1f
internal const val HALF: Float = 2f
internal const val FIRST: Int = 0
internal const val NEXT: Int = 1
internal const val SECOND_MS: Long = 1_000L
internal const val TENTH_MS: Long = 100L
