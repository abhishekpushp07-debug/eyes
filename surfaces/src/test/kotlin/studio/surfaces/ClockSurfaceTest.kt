package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockSurface

class ClockSurfaceTest {
    @Test
    fun onlyRowsInArtifactAreSelectableAndDotsCanBeTappedInEitherOrder() {
        val model = ClockModel(mapOf("a" to FIRST, "b" to LAST))
        val chosen = mutableListOf<String>()
        val times = mutableListOf<LongRange>()
        assertTrue(model.select("a", chosen::add))
        assertFalse(model.select("missing", chosen::add))
        assertEquals(listOf("a"), chosen)
        val selection = ClockSurface(model)
        assertTrue(selection.tap("b", times::add))
        assertFalse(selection.tap("missing", times::add))
        assertTrue(times.isEmpty())
        assertTrue(selection.tap("a", times::add))
        assertEquals(listOf(FIRST..LAST), times)
        assertNull(selection.start)
    }

    private companion object {
        const val FIRST = 13L
        const val LAST = 30L
    }
}
