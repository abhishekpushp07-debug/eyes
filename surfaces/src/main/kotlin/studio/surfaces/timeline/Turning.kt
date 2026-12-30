package studio.surfaces.timeline

/** One lane as it hangs in this frame, with the words that speak beside it. */
internal class HungStrand(
    val strand: Strand,
    val captions: List<Caption>,
)

/**
 * A clock between the time its paper prints, [from], and the one he was told, [to]. The marks of the paper slide,
 * everything else stands, and what exists at only one of the two times comes or goes.
 */
internal class Turning(
    val dial: String,
    val from: NightPlan,
    val to: NightPlan,
) {
    /** How many minutes each note lies away from its true minute while the clock is not turned. */
    private val away = DoubleArray(to.night.notes.size)

    init {
        for (thing in from.things) away[thing.index] += thing.from
        for (thing in to.things) away[thing.index] -= thing.from
    }

    fun away(thing: Thing): Double = away[thing.index]

    /** The lane between [old] and [new], both laid at one [scale]. [part] runs from 0 to 1. */
    fun hung(
        old: HungStrand,
        new: HungStrand,
        part: Double,
        scale: Double,
    ): HungStrand = Between(this, part, scale).hung(old, new)

    /**
     * A bracket whose two things are neighbours at both times goes with them, and its minutes run, no surer than at the
     * less sure of the two. Null when it cannot.
     */
    fun mark(
        mark: SilenceMark,
        part: Double,
    ): SilenceMark? {
        val old = from.again(mark.quiet) ?: return null
        val new = to.again(mark.quiet) ?: return null
        val start = mix(old.after.to, new.after.to, part)
        val end = mix(old.before.from, new.before.from, part)
        return mark.now(new.sure(old.isSure && new.isSure), start..end)
    }
}

private fun mix(
    old: Double,
    new: Double,
    part: Double,
): Double = old + (new - old) * part

private class Between(
    private val turning: Turning,
    private val part: Double,
    private val scale: Double,
) {
    private val left = FULL - part

    fun hung(
        old: HungStrand,
        new: HungStrand,
    ): HungStrand {
        val (before, after) = old.strand to new.strand
        val ends = mix(before.span.start, after.span.start)..mix(before.span.endInclusive, after.span.endInclusive)
        val now = Strand(after.lane, ends, after.bares, splits(before.splits, after.splits), scale)
        now.off = ::off
        now.strokes = strokes(before.strokes, after.strokes)
        now.knots = knots(before.knots, after.knots)
        now.ghosts = after.ghosts
        return HungStrand(now, captions(old.captions, new.captions))
    }

    private fun mix(
        old: Double,
        new: Double,
    ): Double = mix(old, new, part)

    /** How far under its true place a thing still hangs. */
    private fun off(thing: Thing): Double = turning.away(thing) * scale * left

    /** A thing that moves leaves its knot, or comes into it, as a bead of its own. */
    private fun knots(
        old: List<Knot>,
        new: List<Knot>,
    ): List<Knot> {
        val leans = old.flatMap { knot -> knot.things.map { it.index to knot.lean } }.toMap()
        return new.flatMap { knot ->
            val (moving, resting) = knot.things.partition { turning.away(it) != NOTHING }
            val lean = mix(leans[knot.things.first().index] ?: knot.lean, knot.lean)

            fun bead(things: List<Thing>): Knot {
                val top = knot.from - knot.things.first().from * scale
                val from = things.minOf { top + it.from * scale + off(it) }
                return Knot(from, things.maxOf { top + it.to * scale + off(it) }, lean, things).like(knot)
            }
            moving.map { bead(listOf(it)) } + listOfNotNull(resting.ifEmpty { null }?.let(::bead))
        }
    }

    private fun strokes(
        old: List<Stroke>,
        new: List<Stroke>,
    ): List<Stroke> {
        val stays =
            new.mapNotNull {
                it.thing?.let { thing ->
                    Stroke(it.from + off(thing), it.to + off(thing), thing)
                }
            }
        val before = old.filter { it.thing == null }.associateBy { it.from to it.to }
        val after = new.filter { it.thing == null }.associateBy { it.from to it.to }
        val gone = before.filterKeys { it !in after }.values.map { Stroke(it.from, it.to, ink = left) }
        val come = after.map { (key, it) -> if (key in before) it else Stroke(it.from, it.to, ink = part) }
        return gone + come + stays
    }

    private fun splits(
        old: List<Split>,
        new: List<Split>,
    ): List<Split> {
        val open =
            new.map { split ->
                val same = old.firstOrNull { it.shares(split) }
                val (from, to) = (same ?: split).let { mix(it.from, split.from) to mix(it.to, split.to) }
                Split(from, to, split.pairs, split.silent, if (same == null) part else FULL).like(split)
            }
        val closing = old.filter { split -> new.none { it.shares(split) } }
        return (open + closing.map { Split(it.from, it.to, it.pairs, it.silent, left).like(it) }).sortedBy(Split::from)
    }

    private fun Split.shares(other: Split): Boolean = pairs.any { mine -> other.pairs.any { it.key == mine.key } }

    private val TwoPlaces.key get() = first.index to second.index

    /** The time beside a sliding mark runs with it. */
    private fun captions(
        old: List<Caption>,
        new: List<Caption>,
    ): List<Caption> {
        val before = old.associateBy { it.key }
        val after = new.associateBy { it.key }
        val stay =
            after.map { (key, it) ->
                val same = before[key]
                val y = if (same == null) it.y + off(it.thing) else mix(same.y, it.y)
                it.now(y, it.thing.from + turning.away(it.thing) * left, if (same == null) part else FULL)
            }
        val gone =
            before.filterKeys { it !in after }.values.map {
                val way = turning.away(it.thing) * part
                it.now(it.y - way * scale, it.thing.from - way, left)
            }
        return gone + stay
    }

    private val Caption.key get() = thing.index to other?.index

    private fun Caption.now(
        y: Double,
        minute: Double,
        ink: Double,
    ): Caption = Caption(y, thing, side, other, ink).like(this).also { it.minute = Math.rint(minute) }
}

private const val NOTHING = 0.0
