package studio.surfaces.timeline

/**
 * New things slide down their threads like beads. They cannot pass each other, so the last minute goes first. One takes
 * [EACH] ms and all together no more than [TOGETHER]. Returns how far the thing at [place] of [count] has come.
 */
internal fun fallen(
    place: Int,
    count: Int,
    elapsed: Double,
): Double {
    val wait = if (count > ONE) minOf(BETWEEN, (TOGETHER - EACH) / count.dec()) else AT_ONCE
    val part = ((elapsed - wait * place) / EACH).coerceIn(AT_ONCE, FULL)
    val left = FULL - part
    return FULL - left * left * left
}

internal const val TOGETHER = 600.0
private const val EACH = 220.0
private const val BETWEEN = 90.0
private const val AT_ONCE = 0.0
private const val ONE = 1

/** The new things of a night in the order in which they fall. */
internal class Arrival(
    plan: NightPlan,
    fresh: (Thing) -> Boolean,
) {
    private val places = IntArray(plan.night.notes.size) { STAYS }
    private val falling =
        plan.lanes
            .flatMap(PlannedLane::things)
            .filter(fresh)
            .sortedByDescending(Thing::from)

    init {
        falling.forEachIndexed { place, thing -> places[thing.index] = place }
    }

    fun part(
        thing: Thing,
        elapsed: Double,
    ): Double = places[thing.index].let { if (it == STAYS) FULL else fallen(it, falling.size, elapsed) }
}

/** The same thread while its new things are on their way from the upper [edge]. The ink runs in when the last is down. */
internal fun Strand.falling(
    arrival: Arrival,
    elapsed: Double,
    edge: Double,
): Strand {
    val last = lane.things.minOfOrNull { arrival.part(it, elapsed) } ?: FULL
    if (last == FULL) return this

    fun Thing.lifted(to: Double): Double =
        (edge - ABOVE - to).coerceAtMost(AT_ONCE) * (FULL - arrival.part(this, elapsed))
    val parting = splits.map { Split(it.from, it.to, it.pairs, it.silent, last).like(it) }
    return Strand(lane, span, bares, parting, scale).also { now ->
        now.knots =
            knots.map {
                val up = it.things.first().lifted(it.to)
                Knot(it.from + up, it.to + up, it.lean * last, it.things).like(it)
            }
        now.strokes =
            strokes.map {
                val up = it.thing?.lifted(it.to) ?: AT_ONCE
                Stroke(it.from + up, it.to + up, it.thing, if (it.thing == null) last else FULL)
            }
        now.captions =
            captions.map { Caption(it.y, it.thing, it.side, it.other, arrival.part(it.thing, elapsed)).like(it) }
        now.ghosts = ghosts.map { Ghost(it.y, last) }
    }
}

private const val STAYS = -1
private const val ABOVE = 12.0
