package studio.surfaces.timeline

import kotlin.math.abs

/** Turns the minutes of one lane into heights. The rules of the night itself are not here. */
internal class StrandLayout(
    private val lane: PlannedLane,
    private val view: Strands,
) {
    private val things = lane.things
    private val bares =
        lane.silences
            .map { Bare(it, height(it.gap.at.minutes), height(it.gap.until.minutes)) }
            .filter { it.to - it.from >= SEEN }

    /** How many visible silences lie above each thing: things with the same number may share a knot. */
    private val passed = IntArray(things.size)

    fun lay(): Strand {
        var count = NONE
        for (index in things.indices) {
            while (count < bares.size && bares[count].to <= height(things[index].from)) count++
            passed[index] = count
        }
        return Strand(lane, span(), bares, splits(), view.scale).also {
            it.knots = knots(it.splits)
            it.splits.part(it.knots)
            it.strokes = strokes(it.splits)
            it.captions = captions(it.splits)
            it.ghosts =
                things.filter { thing -> thing.fact.offset != NONE }.map { t -> Ghost(height(t.fact.shown.minutes)) }
        }
    }

    private fun span(): ClosedFloatingPointRange<Double> {
        if (things.isEmpty()) return NOWHERE..NOWHERE
        return height(things.first().from)..height(things.maxOf(Thing::to))
    }

    private fun height(minute: Double): Double = view.height(minute)

    private fun Thing.isPoint(): Boolean = (to - from) * view.scale < BEAD * BOTH

    /** Two contradictions whose knots would touch are one split with both inside. */
    private fun splits(): List<Split> {
        val groups = mutableListOf<MutableList<TwoPlaces>>()
        var end = Double.NEGATIVE_INFINITY
        for (pair in lane.doubles) {
            if (height(pair.from) - end >= BEAD * BOTH) groups.add(mutableListOf())
            groups.last().add(pair)
            end = maxOf(end, height(pair.to))
        }
        return groups.map { pairs ->
            val from = height(pairs.first().from)
            val to = pairs.maxOf { height(it.to) }
            Split(from, to, pairs, bares.filter { it.from < to && it.to > from })
        }
    }

    private fun knots(splits: List<Split>): List<Knot> {
        val open = arrayOfNulls<OpenKnot>(Side.entries.size)
        val done = mutableListOf<OpenKnot>()
        for (index in things.indices) {
            val thing = things[index]
            if (!thing.isPoint()) continue
            val side = sideOf(thing, splits)
            val top = height(thing.from)
            val last = open[side.ordinal]
            if (last != null && top - last.to < BEAD * BOTH && last.passed == passed[index]) {
                last.add(thing, height(thing.to))
            } else {
                val next = OpenKnot(top, height(thing.to), side, passed[index]).apply { add(thing, to) }
                open[side.ordinal] = next
                done.add(next)
            }
        }
        return done.map {
            Knot(it.from, it.to, it.side.lean, it.things).also { knot ->
                knot.above = minOf(BEAD, above(knot.from))
                knot.below = minOf(BEAD, below(knot.to))
            }
        }
    }

    private fun sideOf(
        thing: Thing,
        splits: List<Split>,
    ): Side {
        val y = height(thing.from)
        return splits.firstOrNull { y >= it.from && y <= it.to }?.sideOf(thing) ?: Side.MIDDLE
    }

    /** The thread parts as wide as there is room, and has closed again before it meets other ink. */
    private fun List<Split>.part(knots: List<Knot>) {
        val thread = knots.filter { it.lean == Side.MIDDLE.lean }
        for ((index, split) in withIndex()) {
            val over = getOrNull(index.dec())?.let { split.from - it.to }
            val under = getOrNull(index.inc())?.let { it.from - split.to }
            val knotOver = thread.lastOrNull { it.to < split.from }?.let { split.from - it.to }
            val knotUnder = thread.firstOrNull { it.from > split.to }?.let { it.from - split.to }
            split.above = minOf(above(split.from), parting(over, knotOver))
            split.below = minOf(below(split.to), parting(under, knotUnder))
        }
    }

    /** Two splits share the way between them. A knot sits on the fork, which begins under it and never as a corner. */
    private fun parting(
        split: Double?,
        knot: Double?,
    ): Double {
        val shared = split?.let { it / BOTH } ?: PARTING
        val fork = knot?.let { maxOf(it / BOTH, minOf(it + BEAD, BEAD * BOTH)) } ?: PARTING
        return minOf(PARTING, shared, fork)
    }

    /** Ink covers at most [LEAN] of a silence at each end, whatever it belongs to and however near to it that stands. */
    private fun above(from: Double): Double =
        bares.lastOrNull { it.to <= from }?.let { from - it.to + (it.to - it.from) * LEAN } ?: Double.MAX_VALUE

    private fun below(to: Double): Double =
        bares.firstOrNull { it.from >= to }?.let { it.from - to + (it.to - it.from) * LEAN } ?: Double.MAX_VALUE

    /** What a silence shorter than `shortest` leaves behind is a thin stroke; a stay lies over it, a split cuts it. */
    private fun strokes(splits: List<Split>): List<Stroke> {
        if (things.isEmpty()) return emptyList()
        val ink = mutableListOf<Stroke>()
        var from = span().start
        for (bare in bares) {
            ink.add(Stroke(from, bare.from))
            from = bare.to
        }
        ink.add(Stroke(from, span().endInclusive))
        for (thing in things) if (!thing.isPoint()) ink.add(Stroke(height(thing.from), height(thing.to), thing))
        return ink.flatMap { it.without(splits) }
    }

    private fun Stroke.without(splits: List<Split>): List<Stroke> {
        val left = mutableListOf<Stroke>()
        var top = from
        for (split in splits) {
            val between = thing != null && split.sideOf(thing) == Side.MIDDLE
            if (between || split.end <= top || split.start >= to) continue
            if (split.start > top) left.add(Stroke(top, split.start, thing))
            top = split.end
        }
        if (to > top) left.add(Stroke(top, to, thing))
        return left
    }

    private fun captions(splits: List<Split>): List<Caption> {
        val high = view.words.caption
        val shown = things.indices.filter { lane.room[it] * view.scale >= high }
        return shown.map { index ->
            val thing = things[index]
            val split = if (lane.against.isEmpty()) null else splits.firstOrNull { it.holds(thing) }
            val side = split?.sideOf(thing) ?: Side.MIDDLE
            val other = lane.against[thing]?.takeIf { abs(it.from - thing.from) * view.scale < high }
            val first = if (side == Side.SECOND && other != null) other else thing
            val last = if (first === thing) other else thing
            val hangs = last?.let { split?.sideOf(it) } ?: side
            Caption(height(thing.from), first, hangs, last).also {
                it.tall = lane.near[index] * view.scale >= high + view.words.line
            }
        }
    }

    private fun Split.holds(thing: Thing): Boolean = pairs.any { it.first === thing || it.second === thing }

    private companion object {
        const val NONE = 0
        const val NOWHERE = 0.0
    }
}

private class OpenKnot(
    val from: Double,
    var to: Double,
    val side: Side,
    val passed: Int,
) {
    val things = mutableListOf<Thing>()

    fun add(
        thing: Thing,
        until: Double,
    ) {
        things.add(thing)
        to = maxOf(to, until)
    }
}

/** Half the height of a knot, in dp. */
internal const val BEAD = 4.5

/** The height over which a thread parts in two. */
internal const val PARTING = 18.0

/** A silence lower than this on the screen cannot be seen, let alone touched. */
internal const val SEEN = 2.0
private const val LEAN = 0.3
private const val BOTH = 2.0
