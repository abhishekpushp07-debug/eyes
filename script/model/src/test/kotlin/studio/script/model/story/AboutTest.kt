package studio.script.model.story

import studio.kernel.PlaceId
import studio.kernel.Rng
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** "I left about nine." Nobody is caught in a lie by a minute he never claimed to know. */
class AboutTest {
    @Test
    fun whoSaysAboutClashesOnlyWhereHeDoesAtEveryMinuteHeMayHaveMeant() {
        val gate = seen("gate", "21:00", "gate")
        val road = listOf(Way(PlaceId("gate"), PlaceId("shop"), ROAD))
        // Ten minutes after the gate and a road of fifteen: five are missing.
        val shop = seen("shop", "21:10", "shop")
        assertEquals(ROAD, listOf(gate, shop).clashes(road).single().needs)
        assertEquals(ONE, listOf(gate, shop.copy(about = ROAD - TEN - ONE)).clashes(road).size)
        assertEquals(emptyList(), listOf(gate, shop.copy(about = ROAD - TEN)).clashes(road))
        // Both may be a little wrong, and he may have been at the shop first.
        assertEquals(emptyList(), listOf(gate.copy(about = TWO), shop.copy(about = THREE)).clashes(road))
        assertEquals(emptyList(), listOf(gate, shop.copy(about = TEN + ROAD)).clashes(road))
        assertEquals(ONE, listOf(gate, seen("shop", "21:00", "shop")).clashes().size)
        assertEquals(emptyList(), listOf(gate, seen("shop", "21:00", "shop").copy(about = ONE)).clashes())
    }

    /** A vague witness in between must not hide the exact one behind him. */
    @Test
    fun aVagueFactHidesNoExactOne() {
        val exact = seen("camera", "21:00", "gate")
        val vague = seen("guard", "21:01", "gate").copy(about = THIRTY)
        val shop = seen("shop", "21:02", "shop")
        val road = listOf(Way(PlaceId("gate"), PlaceId("shop"), ROAD))
        val found = listOf(exact, vague, shop).clashes(road).single()
        assertEquals(exact to shop, found.first to found.second)
    }

    /** A silence counts where it is long enough however early or late the two were. It keeps the times that were said. */
    @Test
    fun aSilenceIsOneOnlyIfItSurelyIs() {
        val call = seen("call", "21:00", null)
        val bill = seen("bill", "21:20", null).copy(about = TEN)
        assertEquals(TWENTY, listOf(call, bill).gaps(TEN).single().minutes)
        assertEquals(emptyList(), listOf(call, bill).gaps(TEN + ONE))
        assertEquals(emptyList(), listOf(call.copy(about = ONE), bill).gaps(TEN))
    }

    /** Somebody further back may still have been there, and somebody further on may be back already. */
    @Test
    fun whoStandsBehindTheNearestMayCloseTheSilenceToo() {
        val (exact, late) = fact("exact", SIX) to fact("late", TWELVE, about = ONE)
        val before = fact("vague", TWO, lasts = FOUR, about = FOUR)
        assertEquals(emptyList(), listOf(late, exact, before).gaps(TWO))
        assertEquals(SIX, listOf(late, exact, before).gaps(ONE).single().minutes)
        val after = fact("vague", THIRTEEN, about = SIX)
        assertEquals(emptyList(), listOf(exact, fact("soon", TWELVE), after).gaps(TWO))
    }

    /** Of two that leave it at one minute the vaguer one is named, so that the number says "about". */
    @Test
    fun aSilenceIsNamedByWhatWasSaidAndNeverLooksSurerThanItIs() {
        val (gone, back) = fact("gone", TWO, lasts = FOUR, about = ONE) to fact("back", TWELVE, about = TWO)
        for (exact in listOf(listOf(fact("a", SIX), fact("b", TWELVE)), emptyList())) {
            for (night in listOf(exact + gone + back, listOf(back, gone) + exact)) {
                assertEquals(Gap(gone, back), night.gaps(THREE).single())
            }
        }
        // Whoever was said to leave earlier begins no silence: another one stands in it.
        val early = fact("early", FOUR, about = FOUR)
        assertEquals(Gap(fact("a", SIX), back), listOf(early, fact("a", SIX), back).gaps(TWO).single())
    }

    /** At some minute he may have meant he was gone already, and then only the way was too long. */
    @Test
    fun heIsInTwoPlacesAtOnceOnlyIfHeIsAtEveryMinute() {
        val (hall, shop) =
            fact("hall", THREE, lasts = SIX, about = THREE, place = "p0") to
                fact("shop", FIVE, place = "p1")
        assertEquals(TEN, listOf(hall, shop).clashes(road(TEN)).single().needs)
        assertEquals(NONE, listOf(hall.copy(about = ONE), shop).clashes(road(TEN)).single().needs)
        assertEquals(emptyList(), listOf(hall, shop).clashes())
    }

    @Test
    fun aboutIsNeverLessThanNothing() {
        assertFailsWith<IllegalArgumentException> { seen("call", "21:00", null).copy(about = -ONE) }
    }

    /** Counted by hand: every minute that both may have meant, tried one by one. */
    @Test
    fun theRuleAgreesWithTryingEveryMinute() {
        var random = Rng(SEED)

        fun draw(bound: Int): Int = random.nextInt(bound).also { random = it.second }.first
        repeat(ROUNDS) {
            val road = draw(ROAD).inc()
            val ways = listOf(Way(PlaceId("p0"), PlaceId("p1"), road))
            val night =
                List(draw(ROWS).inc()) { row ->
                    seen("r$row", "21:00", "p${draw(PLACES)}")
                        .copy(offset = draw(THIRTY), lasts = draw(TEN), about = draw(ABOUT))
                }
            val order = night.sortedBy { it.at }
            val late =
                order.filterIndexed { index, later ->
                    order.take(index).any { it.place != later.place && neverFits(it, later, ways) }
                }
            assertEquals(late.map { it.source }.toSet(), night.clashes(ways).map { it.second.source }.toSet())
        }
    }

    /** Held against every world in which each of them meant one minute: what is silent in all of them is a silence. */
    @Test
    fun theSilencesAreThoseOfEveryWorld() {
        var random = Rng(SEED)

        fun draw(bound: Int): Int = random.nextInt(bound).also { random = it.second }.first
        var all = NONE
        repeat(WORLD_ROUNDS) {
            val size = draw(THREE) + TWO
            val night =
                List(size) { fact("r$it", draw(TWENTY), lasts = draw(SIX) * draw(TWO), about = draw(FOUR)) }
            val least = draw(SIX).inc()
            val gaps = night.gaps(least)
            val found = gaps.map { night.goneBy(it.until).sources() }
            assertEquals(night.sureSilences(least), found, "$least $night")
            for (gap in gaps) {
                val (gone, back) = night.partition { it.at < gap.until }
                assertEquals(gone.maxOf { it.until } to back.minOf { it.at }, gap.at to gap.until)
                assertEquals(gone.filter { it.until == gap.at }.maxOf { it.about }, gap.after.about)
                assertEquals(back.filter { it.at == gap.until }.maxOf { it.about }, gap.before.about)
            }
            all += gaps.size
        }
        assertTrue(all > WORLD_ROUNDS / TWO, "$all")
    }

    /** Every small pair there is, with no road, a short one and a long one. */
    @Test
    fun thePairsAreThoseOfEveryWorld() {
        val stays = (NONE..FOUR).flatMap { lasts -> (NONE..THREE).map { fact("a", TEN, lasts, it, "p0") } }
        val others =
            stays.flatMap { one ->
                (NONE..TEN).map { one.copy(Target.Text("b"), offset = TEN + it, place = PlaceId("p1")) }
            }
        val pairs = stays.flatMap { a -> others.map { b -> a to b } }
        for ((a, b) in pairs) {
            val worlds = listOf(a, b).worlds().map { (x, y) -> x.apart(y) }
            for (way in listOf(null, ONE, SIX)) {
                val needs =
                    when {
                        worlds.all { it == null } -> NONE
                        worlds.all { it == null || it < (way ?: NONE) } -> way
                        else -> null
                    }
                val clash = listOf(a, b).clashes(way?.let(::road).orEmpty()).singleOrNull()
                assertEquals(needs, clash?.needs, "$a $b $way")
            }
        }
    }

    private fun neverFits(
        first: LaneFact,
        second: LaneFact,
        ways: List<Way>,
    ): Boolean = first.meant().all { a -> second.meant().all { b -> listOf(a, b).clashes(ways).isNotEmpty() } }

    private fun LaneFact.meant() = (-about..about).map { copy(offset = offset + it, about = NONE) }

    private fun List<LaneFact>.worlds(): List<List<LaneFact>> =
        fold(listOf(emptyList())) { worlds, one -> worlds.flatMap { world -> one.meant().map { world + it } } }

    private fun List<LaneFact>.goneBy(minute: StoryInstant) = filter { it.at < minute }

    private fun List<LaneFact>.sources(): Set<Target> = mapTo(mutableSetOf()) { it.source }

    /** Who was gone before each stretch of [least] minutes that nobody vouches for in any world, the earliest first. */
    private fun List<LaneFact>.sureSilences(least: Int): List<Set<Target>> =
        worlds()
            .map { world ->
                world
                    .map { it.at to world.goneBy(it.at) }
                    .filter { (back, gone) -> gone.isNotEmpty() && gone.all { back - it.until >= least } }
                    .map { (_, gone) -> gone.sources() }
                    .toSet()
            }.reduce { sure, next -> sure intersect next }
            .sortedBy { it.size }

    /** The minutes from leaving one to arriving at the other; null when both hold him at once. */
    private fun LaneFact.apart(other: LaneFact): Long? {
        val (first, second) = listOf(this, other).sortedBy { it.at }
        return (second.at - first.until).takeIf { it >= NONE && first.at != second.at }
    }

    private fun road(minutes: Int) = listOf(Way(PlaceId("p0"), PlaceId("p1"), minutes))

    /** [at] is counted in minutes from nine o'clock. */
    private fun fact(
        source: String,
        at: Int,
        lasts: Int = NONE,
        about: Int = NONE,
        place: String? = null,
    ) = seen(source, "21:00", place).copy(offset = at, lasts = lasts, about = about)

    private fun seen(
        source: String,
        clock: String,
        place: String?,
    ) = LaneFact(
        Target.Text(source),
        LaneId("he"),
        StoryInstant(DAY, checkNotNull(StoryClock.parse(clock).getOrNull())),
        place = place?.let(::PlaceId),
    )

    private companion object {
        val DAY = checkNotNull(StoryDate.parse("22 Feb 2028").getOrNull())
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
        const val FIVE = 5
        const val SIX = 6
        const val TEN = 10
        const val TWELVE = 12
        const val THIRTEEN = 13
        const val ROAD = 15
        const val TWENTY = 20
        const val THIRTY = 30
        const val ABOUT = 6
        const val PLACES = 3
        const val ROWS = 6
        const val ROUNDS = 300
        const val WORLD_ROUNDS = 2_000
        const val SEED = 45L
    }
}
