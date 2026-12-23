package studio.apps.evidence

import studio.apps.evidence.drop.Flight
import studio.apps.evidence.drop.PinDrop
import studio.apps.evidence.drop.Point
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PinDropTest {
    @Test
    fun grantsFromOtherScreensStillUpdateOnce() {
        val dock = PinDrop(SEED, EMPTY)
        val events = mutableListOf<Flight?>()
        assertTrue(dock.accept(NEXT, ONE, null, events::add))
        assertFalse(dock.accept(NEXT, EMPTY, null, events::add))
        assertEquals(ONE, dock.count)
        assertEquals(listOf<Flight?>(null), events)
    }

    @Test
    fun travelClampsAtBothEndsAndLiftsAtMidpoint() {
        val flight = Flight(Point(ORIGIN, Y), Point(END, Y), Y)
        assertEquals(flight.source, flight.position(SEED))
        assertEquals(Point(MID, ORIGIN), flight.position(HALF_TIME))
        assertEquals(flight.dock, flight.position(Long.MAX_VALUE))
    }

    private companion object {
        const val SEED = 0L
        const val NEXT = 1L
        const val EMPTY = 0
        const val ONE = 1
        const val ORIGIN = 0f
        const val END = 100f
        const val MID = 50f
        const val Y = 20f
        const val HALF_TIME = 210L
    }
}
