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

    private fun neverFits(
        first: LaneFact,
        second: LaneFact,
        ways: List<Way>,
    ): Boolean = first.meant().all { a -> second.meant().all { b -> listOf(a, b).clashes(ways).isNotEmpty() } }

    private fun LaneFact.meant() = (-about..about).map { copy(offset = offset + it, about = NONE) }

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
        const val ROAD = 15
        const val TEN = 10
        const val TWENTY = 20
        const val THIRTY = 30
        const val ABOUT = 6
        const val PLACES = 3
        const val ROWS = 6
        const val ROUNDS = 300
        const val SEED = 45L
    }
}
