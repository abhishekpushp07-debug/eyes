package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.surfaces.clock.TimeAxis

class TimeAxisTest {
    @Test
    fun zoomKeepsFocusAndSplitsNearbyDots() {
        val axis = TimeAxis(ORIGIN, WIDTH, WIDTH)
        val events = mapOf("first" to AT, "second" to AT.inc())
        val cluster = axis.clusters(events).single()
        assertEquals(events.keys.toList(), cluster.rows)
        val zoomed = axis.zoom(AT.toDouble(), FACTOR)
        assertEquals(AT.toDouble(), zoomed.position(AT), TOLERANCE)
        assertEquals(events.size, zoomed.clusters(events).size)
        assertEquals(cluster, axis.hit(AT + RADIUS, listOf(cluster)))
        assertNull(axis.hit(AT.inc() + RADIUS, listOf(cluster)))
    }

    @Test
    fun adaptiveTicksAndDurations() {
        listOf(MINUTE, TEN, HOUR, DAY).forEach { tick ->
            val axis = TimeAxis(ORIGIN, tick * LABELS, WIDTH)
            assertEquals(tick, axis.tickMinutes)
            assertEquals("$tick min", axis.duration(AT, AT + tick, "min"))
            assertEquals("$tick min", axis.duration(AT + tick, AT, "min"))
        }
    }

    private companion object {
        const val ORIGIN = 0.0
        const val LABELS = 10.0
        const val WIDTH = 560.0
        const val FACTOR = 12.0
        const val MINUTE = 1L
        const val TEN = 10L
        const val HOUR = 60L
        const val DAY = 1440L
        const val AT = 100L
        const val RADIUS = 24.0
        const val TOLERANCE = 0.0001
    }
}
