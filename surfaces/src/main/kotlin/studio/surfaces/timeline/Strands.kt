package studio.surfaces.timeline

import studio.script.model.story.Gap

/** Where a thing hangs: on the thread, or on one of the two strands while the lane is in two places. */
internal enum class Side { MIDDLE, FIRST, SECOND }

/** All heights are dp under the first minute of the night, so that a pan moves the picture and lays nothing anew. */
internal class Bare(
    val gap: Gap,
    val from: Double,
    val to: Double,
)

/** Ink along the thread. A stay carries its [thing]; without one the stroke only bridges people being quiet. */
internal class Stroke(
    val from: Double,
    val to: Double,
    val thing: Thing? = null,
)

/** Points that stand as one. [above] and [below] are what it covers beyond its first and its last minute. */
internal class Knot(
    val from: Double,
    val to: Double,
    val side: Side,
    val things: List<Thing>,
) {
    var above: Double = BEAD
        internal set
    var below: Double = BEAD
        internal set
}

/** Two strands from [from] to [to]. The thread parts [above] and closes [below]. */
internal class Split(
    val from: Double,
    val to: Double,
    val pairs: List<TwoPlaces>,
    val bare: Boolean,
) {
    var above: Double = PARTING
        internal set
    var below: Double = PARTING
        internal set
    val start: Double get() = from - above
    val end: Double get() = to + below

    fun sideOf(thing: Thing): Side =
        if (thing.fact.place == null || thing.fact.place ==
            pairs
                .first()
                .first.fact.place
        ) {
            Side.FIRST
        } else {
            Side.SECOND
        }
}

/** Words beside the thread, centred on [y]. With [other] there is room for two names only, one for each strand. */
internal class Caption(
    val y: Double,
    val thing: Thing,
    val side: Side,
    val other: Thing? = null,
)

/** One lane as it is drawn. [ghosts] are the heights where a wrong clock had put its things. */
internal class Strand(
    val lane: PlannedLane,
    val bares: List<Bare>,
    val splits: List<Split>,
) {
    var strokes: List<Stroke> = emptyList()
        internal set
    var knots: List<Knot> = emptyList()
        internal set
    var captions: List<Caption> = emptyList()
        internal set
    var ghosts: List<Double> = emptyList()
        internal set
}

/** A night at one zoom. [words] is the height of a caption in dp at the reader's font size. */
internal class Strands(
    val plan: NightPlan,
    val scale: Double,
    val words: Double,
) {
    val lanes: List<Strand> = plan.lanes.map { StrandLayout(it, plan.origin, this).lay() }
}
