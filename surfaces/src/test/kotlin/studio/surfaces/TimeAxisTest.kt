package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.surfaces.clock.AxisEvents
import studio.surfaces.clock.TimeAxis

class TimeAxisTest {
    @Test
    fun zoomKeepsFocusAndSplitsNearbyDots() {
        val axis = TimeAxis(ORIGIN, WIDTH, WIDTH)
        val rows = listOf("first", "second")
        val events = AxisEvents(rows) { if (it == rows.first()) AT else AT.inc() }
        val cluster = axis.clusters(events).single()
        assertEquals(rows, cluster.rows)
        val zoomed = axis.zoom(AT.toDouble(), FACTOR)
        assertEquals(AT.toDouble(), zoomed.position(AT), TOLERANCE)
        assertEquals(events.size, zoomed.clusters(events).size)
        assertEquals(cluster, axis.hit(AT + RADIUS, listOf(cluster)))
        assertNull(axis.hit(AT.inc() + RADIUS, listOf(cluster)))
    }

    @Test
    fun panAndZoomDoNotRescanTheSourceOrDropTiesAtTheViewBoundary() {
        val times = linkedMapOf("after" to AT.inc(), "same" to AT, "before" to AT.dec(), "also" to AT)
        val visited = mutableListOf<String>()
        val events =
            AxisEvents(times.keys.toList()) {
                visited.add(it)
                times.getValue(it)
            }
        val axis = TimeAxis(AT.toDouble(), MINUTE.toDouble(), WIDTH)
        val visible = axis.clusters(events)
        assertEquals(listOf("same", "also"), visible.first().rows)
        assertEquals(listOf("after"), visible.last().rows)
        val moved = axis.pan(-WIDTH / HALF)
        assertEquals(listOf("after"), moved.clusters(events).single().rows)
        val wider = axis.zoom(ORIGIN, MINUTE / HALF)
        assertEquals(listOf("same", "also", "after"), wider.clusters(events).flatMap { it.rows })
        assertEquals(times.keys.toList(), visited)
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
        const val HALF = 2.0
        const val MINUTE = 1L
        const val TEN = 10L
        const val HOUR = 60L
        const val DAY = 1440L
        const val AT = 100L
        const val RADIUS = 24.0
        const val TOLERANCE = 0.0001
    }
}
