package studio.surfaces.timeline

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NightFallTest {
    @Test
    fun oneTakesItsTimeAndAllTogetherNoMoreThanTheirs() {
        assertEquals(START, fallen(FIRST, ONE, START))
        assertTrue(fallen(FIRST, ONE, EACH - A_LITTLE) < FULL)
        assertEquals(FULL, fallen(FIRST, ONE, EACH))
        assertEquals(FULL, fallen(MANY.dec(), MANY, TOGETHER), NEAR)
        assertEquals(START, fallen(MANY.dec(), MANY, TOGETHER - EACH - A_LITTLE))
    }

    @Test
    fun beadsOfOneThreadNeverPassEachOther() {
        val plan = NightPlan(night("a 21:00", "b 21:20", "c 21:21-21:50", "d 22:30"))
        val strand = Strands(plan, SCALE, WordRoom(WORDS, WORDS)).lanes.single()
        val arrival = Arrival(plan) { true }
        var elapsed = START
        while (elapsed <= TOGETHER) {
            val now = strand.falling(arrival, elapsed, START)
            val inOrder = now.knots.zipWithNext { upper, lower -> lower.from - upper.to }
            assertTrue(inOrder.all { it >= -NEAR }, "$elapsed: $inOrder")
            elapsed += A_LITTLE
        }
        assertEquals(strand, strand.falling(arrival, TOGETHER, START))
    }

    @Test
    fun everythingWaitsAboveTheEdgeAndWhatIsOldStays() {
        val plan = NightPlan(night("a 21:00", "b 21:20", "c 22:30"))
        val strand = Strands(plan, SCALE, WordRoom(WORDS, WORDS)).lanes.single()
        val now = strand.falling(Arrival(plan) { it.note.words == "c" }, START, EDGE)
        assertEquals(strand.knots.dropLast(ONE).map(Knot::from), now.knots.dropLast(ONE).map(Knot::from))
        assertTrue(now.knots.last().to < EDGE)
        assertEquals(START, now.captions.last().ink)
    }

    private companion object {
        const val START = 0.0
        const val EACH = 220.0
        const val A_LITTLE = 10.0
        const val FIRST = 0
        const val ONE = 1
        const val MANY = 40
        const val SCALE = 3.0
        const val WORDS = 20.0
        const val EDGE = 30.0
        const val NEAR = 0.000_1
    }
}
