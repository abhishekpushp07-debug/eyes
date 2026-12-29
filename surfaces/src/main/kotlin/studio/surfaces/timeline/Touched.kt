package studio.surfaces.timeline

import studio.script.model.story.LaneId
import kotlin.math.abs

/** What lies under a finger. */
internal sealed interface Touched {
    data object Empty : Touched

    /** The bare thread, and the minute that was touched. */
    data class Silence(
        val lane: LaneId,
        val quiet: Quiet,
        val at: Double,
    ) : Touched

    /** One knot or one stay, with everything that is in it. */
    data class Knotted(
        val things: List<Thing>,
    ) : Touched

    /** A split: the two things that cannot both be true. */
    data class Both(
        val first: Thing,
        val second: Thing,
    ) : Touched
}

/** What the thread shows at the height [y]. Where it is bare it is a silence, however near the next knot may be. */
internal fun Strands.touched(
    strand: Strand,
    y: Double,
): Touched {
    val silence = strand.bares.firstOrNull { y > it.from + strand.leanAfter(it) && y < it.to - strand.leanBefore(it) }
    if (silence != null) return Touched.Silence(strand.lane.lane.id, silence.quiet, plan.origin + y / scale)
    val split = strand.splits.firstOrNull { y >= it.start && y <= it.end }
    if (split != null) {
        val pair = split.pairs.minBy { abs(height(it.from) - y) + abs(height(it.to) - y) }
        return Touched.Both(pair.first, pair.second)
    }
    return strand.ink(y)
}

/** A finger is thicker than a knot: the nearest one within reach, unless it lies on a stay. */
private fun Strand.ink(y: Double): Touched {
    val knot = knots.minByOrNull { it.away(y) }
    val stay = strokes.firstOrNull { it.thing != null && y >= it.from && y <= it.to }?.thing
    val reach = if (stay == null) REACH else BEAD
    return when {
        knot != null && knot.away(y) <= reach -> Touched.Knotted(knot.things)
        stay != null -> Touched.Knotted(listOf(stay))
        else -> Touched.Empty
    }
}

/** The words beside the thread stand for the thing they name. [held] is what the hand holds already. */
internal fun Strands.spoken(
    strand: Strand,
    held: List<Thing>,
    y: Double,
): Touched {
    val near = speaking(strand, held).minByOrNull { abs(it.y - y) }
    if (near == null || abs(near.y - y) > maxOf(words.caption, FINGER) * HALF) return Touched.Empty
    if (near.other != null) return Touched.Both(near.thing, near.other)
    return Touched.Knotted(strand.knots.firstOrNull { near.thing in it.things }?.things ?: listOf(near.thing))
}

private fun Knot.away(y: Double): Double = maxOf(from - y, y - to, ON_IT)

private fun Strand.leanAfter(bare: Bare): Double =
    splits.firstOrNull { it.to == bare.from }?.below ?: knots.firstOrNull { it.to == bare.from }?.below ?: ON_IT

private fun Strand.leanBefore(bare: Bare): Double =
    splits.firstOrNull { it.from == bare.to }?.above ?: knots.firstOrNull { it.from == bare.to }?.above ?: ON_IT

private const val HALF = 0.5
private const val REACH = FINGER * HALF
private const val ON_IT = 0.0
