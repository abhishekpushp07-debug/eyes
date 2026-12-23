package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockSurface

class ToolsA11yTest {
    @Test
    fun burstsAnnounceOnlyLatestCountAndListActionsSubmitWithoutGestures() {
        val announcements = ToolsA11y()
        assertEquals(FIRST, announcements.update(FIRST, START))
        assertNull(announcements.update(FIRST.inc(), START.inc()))
        assertNull(announcements.update(LAST, DUE.dec()))
        assertEquals(LAST, announcements.poll(DUE))
        assertNull(announcements.poll(DUE.inc()))
        val selector = ClockSurface(ClockModel(mapOf("a" to START, "b" to DUE)))
        val submitted = mutableListOf<LongRange>()
        assertTrue(selector.begin("a"))
        assertTrue(selector.finish("b", submitted::add))
        assertEquals(listOf(START..DUE), submitted)
    }

    private companion object {
        const val FIRST = 2
        const val LAST = 6
        const val START = 200L
        const val DUE = 1200L
    }
}
