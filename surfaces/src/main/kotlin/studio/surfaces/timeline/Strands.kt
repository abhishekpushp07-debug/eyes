package studio.surfaces.timeline

import studio.script.model.story.Gap

/** Where a thing hangs: on the thread, or on one of the two strands while the lane is in two places. */
internal enum class Side(
    val lean: Double,
) {
    MIDDLE(ON_THREAD),
    FIRST(-FULL),
    SECOND(FULL),
}

/** All heights are dp under the first minute of the night, so that a pan moves the picture and lays nothing anew. */
internal class Bare(
    val quiet: Quiet,
    val from: Double,
    val to: Double,
) {
    val gap: Gap get() = quiet.gap
}

/** Ink along the thread. A stay carries its [thing]; without one the stroke only bridges people being quiet. */
internal class Stroke(
    val from: Double,
    val to: Double,
    val thing: Thing? = null,
    val ink: Double = FULL,
)

/**
 * Points that stand as one. [above] and [below] are what it covers beyond its first and its last minute, and [lean] is
 * how far it hangs beside the thread, from the first strand to the second.
 */
internal class Knot(
    val from: Double,
    val to: Double,
    val lean: Double,
    val things: List<Thing>,
) {
    var above: Double = BEAD
        internal set
    var below: Double = BEAD
        internal set

    fun like(other: Knot): Knot {
        above = other.above
        below = other.below
        return this
    }
}

/**
 * Two strands from [from] to [to], bare where [silent]. The thread parts [above] and closes [below]. [open] is 1 when
 * they stand apart.
 */
internal class Split(
    val from: Double,
    val to: Double,
    val pairs: List<TwoPlaces>,
    val silent: List<Bare>,
    val open: Double = FULL,
) {
    private val places = pairs.first().let { it.first.fact.place to it.second.fact.place }
    val bare: Boolean get() = silent.any { it.from <= from && it.to >= to }
    var above: Double = PARTING
        internal set
    var below: Double = PARTING
        internal set
    val start: Double get() = from - above
    val end: Double get() = to + below

    fun like(other: Split): Split {
        above = other.above
        below = other.below
        return this
    }

    /** What belongs to neither of the two places hangs between the strands: another place, or none at all. */
    fun sideOf(thing: Thing): Side =
        when (thing.fact.place) {
            places.first -> Side.FIRST
            places.second -> Side.SECOND
            else -> Side.MIDDLE
        }
}

/**
 * Words beside the thread, centred on [y]. With [other] there is room for two names only, one for each strand, and
 * [side] is where the lower one hangs.
 */
internal class Caption(
    val y: Double,
    val thing: Thing,
    val side: Side,
    val other: Thing? = null,
    val ink: Double = FULL,
) {
    /** The minute it says. It runs while the thing slides. */
    var minute: Double = thing.from
        internal set

    /** There is room for a second line. */
    var tall: Boolean = false
        internal set

    fun like(other: Caption): Caption {
        tall = other.tall
        minute = other.minute
        return this
    }
}

/** The pale tick a wrong clock leaves where it had put a thing. */
internal class Ghost(
    val y: Double,
    val ink: Double = FULL,
)

/** One lane as it is drawn, from its first thing to the end of its last one. */
internal class Strand(
    val lane: PlannedLane,
    val span: ClosedFloatingPointRange<Double>,
    val bares: List<Bare>,
    val splits: List<Split>,
    /** The dp a minute takes. */
    val scale: Double,
) {
    var strokes: List<Stroke> = emptyList()
        internal set
    var knots: List<Knot> = emptyList()
        internal set
    var captions: List<Caption> = emptyList()
        internal set
    var ghosts: List<Ghost> = emptyList()
        internal set

    /** How far under its true place a thing hangs while a clock turns. */
    var off: (Thing) -> Double = { ON_THREAD }
        internal set
}

/** The height in dp of a caption, and of the second line it may take, at the reader's font size. */
internal data class WordRoom(
    val caption: Double,
    val line: Double,
)

/** A night at one zoom. */
internal class Strands(
    val plan: NightPlan,
    val scale: Double,
    val words: WordRoom,
) {
    val lanes: List<Strand> = plan.lanes.map { StrandLayout(it, this).lay() }

    fun height(minute: Double): Double = (minute - plan.origin) * scale
}

/** Lays anew only when the clocks, the zoom or the reader's font change. A pan finds the same strands again. */
internal class StrandMemory {
    private var last: Strands? = null

    fun at(
        plan: NightPlan,
        scale: Double,
        words: WordRoom,
    ): Strands =
        last?.takeIf { it.plan === plan && it.scale == scale && it.words == words }
            ?: Strands(plan, scale, words).also { last = it }
}

internal const val FULL = 1.0
private const val ON_THREAD = 0.0
