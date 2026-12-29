package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.clock.ClockLanes.Axis
import studio.surfaces.clock.ClockLanes.Hit
import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockModel.Lane
import studio.surfaces.clock.RangeBars

/** JVM geometry fixture for the two captures. Android image comparisons remain open. */
internal class RangeBarsShotsTest {
    @Test fun twoZoomsKeepOriginalStatementsAndNeverAlignCoincidentDots() {
        val sources = records().lanes
        val model = ClockModel(listOf(Lane("A", sources[0].statements.take(1)), sources[1]))
        for (zoom in listOf(0.25, 12.0)) {
            val view = RangeBars(model, Axis(110.0, zoom), 48.0)
            assertEquals(1, view.glyphs.count { !it.dot })
            assertEquals(6, view.glyphs.count { it.dot })
            val coincident = view.glyphs.filter { it.at in listOf(Hit(1, 0), Hit(1, 2)) }
            assertEquals(coincident.first().from, coincident.last().from, 0.0)
            assertNotEquals(coincident.first().y, coincident.last().y)
            assertEquals(if (zoom < 1) 336.0 else 144.0, view.height, 0.0)
        }
        assertEquals((0..5).map { "B$it" }, model.lanes[1].statements.map { it.words })
    }
}
