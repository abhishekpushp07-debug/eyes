package studio.surfaces.timeline

/** Turns the minutes of one lane into heights. The rules of the night itself are not here. */
internal class StrandLayout(
    private val lane: PlannedLane,
    private val origin: Double,
    private val view: Strands,
) {
    private val things = lane.things
    private val bares =
        lane.silences
            .map { Bare(it, height(it.at.minutes), height(it.until.minutes)) }
            .filter { it.to - it.from >= SEEN }

    /** How many visible silences lie above each thing: things with the same number may share a knot. */
    private val passed = IntArray(things.size)

    fun lay(): Strand {
        var count = NONE
        for (index in things.indices) {
            while (count < bares.size && bares[count].to <= height(things[index].from)) count++
            passed[index] = count
        }
        return Strand(lane, bares, splits()).also {
            it.knots = knots(it.splits)
            it.splits.part(it.knots)
            it.strokes = strokes(it.splits)
            it.captions = captions(it.splits)
            it.ghosts = things.filter { thing -> thing.fact.offset != NONE }.map { t -> height(t.fact.shown.minutes) }
        }
    }

    private fun height(minute: Double): Double = (minute - origin) * view.scale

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
            Split(from, to, pairs, bares.any { it.from <= from && it.to >= to && to > from })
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
        return done.map { it.close(bares) }
    }

    private fun sideOf(
        thing: Thing,
        splits: List<Split>,
    ): Side {
        val y = height(thing.from)
        return splits.firstOrNull { y >= it.from && y <= it.to }?.sideOf(thing) ?: Side.MIDDLE
    }

    /** The thread parts as wide as there is room, and a silence keeps most of its length. */
    private fun List<Split>.part(knots: List<Knot>) {
        for (split in this) {
            val over = knots.lastOrNull { it.side == Side.MIDDLE && it.to < split.from }
            val under = knots.firstOrNull { it.side == Side.MIDDLE && it.from > split.to }
            val silentOver = bares.firstOrNull { it.to == split.from }
            val silentUnder = bares.firstOrNull { it.from == split.to }
            split.above = roomFor(PARTING, silentOver, over?.let { split.from - it.to })
            split.below = roomFor(PARTING, silentUnder, under?.let { it.from - split.to })
        }
    }

    /** What a silence shorter than `shortest` leaves behind is a thin stroke; a stay lies over it, a split cuts it. */
    private fun strokes(splits: List<Split>): List<Stroke> {
        if (things.isEmpty()) return emptyList()
        val ink = mutableListOf<Stroke>()
        var from = height(things.first().from)
        for (bare in bares) {
            ink.add(Stroke(from, bare.from))
            from = bare.to
        }
        ink.add(Stroke(from, height(things.maxOf(Thing::to))))
        for (thing in things) if (!thing.isPoint()) ink.add(Stroke(height(thing.from), height(thing.to), thing))
        return ink.flatMap { it.without(splits) }
    }

    private fun Stroke.without(splits: List<Split>): List<Stroke> {
        val left = mutableListOf<Stroke>()
        var top = from
        for (split in splits) {
            if (split.end <= top || split.start >= to) continue
            if (split.start > top) left.add(Stroke(top, split.start, thing))
            top = split.end
        }
        if (to > top) left.add(Stroke(top, to, thing))
        return left
    }

    private fun captions(splits: List<Split>): List<Caption> {
        val shown = things.indices.filter { lane.room[it] * view.scale >= view.words }.map(things::get)
        if (lane.against.isEmpty()) return shown.map { Caption(height(it.from), it, Side.MIDDLE) }
        return shown.map { thing ->
            val other = lane.against[thing]?.takeUnless { hidden -> shown.any { it === hidden } }
            val split = splits.firstOrNull { it.holds(thing) }
            val side = split?.sideOf(thing) ?: Side.MIDDLE
            val first = if (side == Side.SECOND && other != null) other else thing
            Caption(height(thing.from), first, side, if (first === thing) other else thing)
        }
    }

    private fun Split.holds(thing: Thing): Boolean = pairs.any { it.first === thing || it.second === thing }

    private companion object {
        const val NONE = 0
    }
}

private class OpenKnot(
    val from: Double,
    var to: Double,
    val side: Side,
    val passed: Int,
) {
    private val things = mutableListOf<Thing>()

    fun add(
        thing: Thing,
        until: Double,
    ) {
        things.add(thing)
        to = maxOf(to, until)
    }

    fun close(bares: List<Bare>): Knot =
        Knot(from, to, side, things).also { knot ->
            knot.above = roomFor(BEAD, bares.getOrNull(passed.dec())?.takeIf { it.to == from }, null)
            knot.below = roomFor(BEAD, bares.getOrNull(passed)?.takeIf { it.from == to }, null)
        }
}

/** Ink may lean into a silence, but only so far that most of it stays bare. */
private fun roomFor(
    wish: Double,
    silence: Bare?,
    ink: Double?,
): Double =
    when {
        silence != null -> minOf(wish, (silence.to - silence.from) * LEAN)
        ink != null -> minOf(wish, ink / BOTH)
        else -> wish
    }

/** Half the height of a knot, in dp. */
internal const val BEAD = 4.5

/** The height over which a thread parts in two. */
internal const val PARTING = 14.0

/** A silence lower than this on the screen cannot be seen, let alone touched. */
internal const val SEEN = 2.0
private const val LEAN = 0.3
private const val BOTH = 2.0
