package studio.surfaces.timeline

/**
 * The things under his fingers: at most two, the older one first, or the few of one knot he has yet to choose from, or
 * the clock whose sentence he reads.
 */
internal data class Holding(
    val things: List<Thing> = emptyList(),
    val several: List<Thing> = emptyList(),
    val dial: NightDial? = null,
) {
    /** A third thing lets the older one go. A held thing touched again is let go, and so is all by a touch on nothing. */
    fun touch(touched: Touched): Holding =
        when (touched) {
            is Touched.Both -> Holding(listOf(touched.first, touched.second))
            is Touched.Knotted -> touched.things.singleOrNull()?.let(::take) ?: copy(several = touched.things)
            else -> Holding()
        }

    fun take(thing: Thing): Holding = Holding(if (thing in things) things - thing else (things + thing).takeLast(PAIR))

    val isEmpty: Boolean get() = things.isEmpty() && several.isEmpty() && dial == null

    /** The same things after a clock was turned. */
    fun again(plan: NightPlan): Holding = Holding(things.map(plan::again), several.map(plan::again), dial)

    /** As much of it as another night has too. */
    fun within(plan: NightPlan): Holding =
        Holding(
            things.mapNotNull(plan::of),
            several.mapNotNull(plan::of),
            plan.night.dials.firstOrNull { it.id == dial?.id },
        )

    /** Whose words must be readable now. */
    val asked: List<Thing> get() = things + several.take(ONE)

    private companion object {
        const val ONE = 1
        const val PAIR = 2
    }
}
