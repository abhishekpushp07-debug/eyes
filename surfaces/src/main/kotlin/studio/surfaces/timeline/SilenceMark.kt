package studio.surfaces.timeline

import studio.script.model.story.Gap
import studio.script.model.story.LaneId
import kotlin.math.abs
import kotlin.math.pow

/**
 * The bracket in a silence. It grows out of the finger at the minute [at], up and down with one speed, so the nearer end
 * is bitten first and the hand feels how far the other one is.
 */
internal class SilenceMark(
    val lane: LaneId,
    val quiet: Quiet,
    val at: Double,
) {
    val gap: Gap get() = quiet.gap
    val from: Double = gap.at.minutes
    val to: Double = gap.until.minutes
    private val up = at - from
    private val down = to - at

    /** The minutes it spans after [elapsed] ms. */
    fun span(elapsed: Double): ClosedFloatingPointRange<Double> {
        val length = maxOf(up, down) * eased(elapsed / GROWS)
        return maxOf(from, at - length)..minOf(to, at + length)
    }

    /** How many ends it has bitten. */
    fun bites(elapsed: Double): Int =
        span(elapsed).let { now -> listOf(now.start <= from, now.endInclusive >= to).count { it } }

    /** The words arrive when both ends are held, and not before. */
    fun words(elapsed: Double): Double = ((elapsed - GROWS) / SPEAKS).coerceIn(NOT_YET, FULL)

    /** How far everything else has stepped back. */
    fun nearness(elapsed: Double): Double = eased(elapsed / GROWS)

    fun sameAs(other: SilenceMark?): Boolean = other != null && other.lane == lane && other.gap == gap

    companion object {
        /** From the touch until nothing moves any more. */
        const val DONE: Double = 300.0

        /** Before this a finger may still turn out to scroll. */
        const val SETTLES: Double = 120.0
        private const val GROWS = 180.0
        private const val SPEAKS = 120.0
        private const val NOT_YET = 0.0
        private const val SOFT = 2.0

        private fun eased(part: Double): Double = FULL - (FULL - part.coerceIn(NOT_YET, FULL)).pow(SOFT)
    }
}

/** What one finger is doing. The screen asks after every event and does what it says. */
internal class NightFinger(
    private val slop: Double,
    private val touched: (x: Double, y: Double) -> Touched,
) {
    enum class Does { WAITS, SCROLLS, MARKS }

    private var start = Spot(NOWHERE, NOWHERE, NOWHERE)
    private var on: Touched = Touched.Empty
    var does = Does.WAITS
        private set
    var mark: SilenceMark? = null
        private set

    /** A bare stretch answers in the next frame. Whether the finger only wanted to scroll shows a moment later. */
    fun down(spot: Spot) {
        start = spot
        on = touched(spot.x, spot.y)
        mark = on.asMark()
    }

    fun move(spot: Spot) {
        val away = maxOf(abs(spot.x - start.x), abs(spot.y - start.y)) > slop
        if (does == Does.WAITS && away) {
            does =
                if (on == Touched.Empty ||
                    spot.millis - start.millis < SilenceMark.SETTLES
                ) {
                    Does.SCROLLS
                } else {
                    Does.MARKS
                }
            if (does == Does.SCROLLS) mark = null
        }
        // Drawn along the thread it finds the silence it is over, also when it began on the thing before it.
        if (does == Does.MARKS) {
            val next = touched(spot.x, spot.y).asMark()
            if (next != null && !next.sameAs(mark)) mark = next
        }
    }

    /** What was tapped, when the finger neither scrolled nor marked. */
    fun up(): Touched = if (does == Does.WAITS && mark == null) on else Touched.Empty

    private fun Touched.asMark(): SilenceMark? =
        (this as? Touched.Silence)?.let { SilenceMark(it.lane, it.quiet, it.at) }

    internal data class Spot(
        val x: Double,
        val y: Double,
        val millis: Double,
    )

    private companion object {
        const val NOWHERE = 0.0
    }
}
