package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.cross.OrderRow
import studio.surfaces.cross.earlier
import studio.surfaces.cross.later

class OrderRowTest {
    private fun row(): OrderRow<String> {
        val row = OrderRow<String>(setOf(TWO, FOUR))
        assertEquals(FOUR, row.capacity)
        listOf("a", "b", "c", "d").forEachIndexed { index, item ->
            assertTrue(row.set(index, item))
            assertEquals(index.inc() in setOf(TWO, FOUR), row.complete)
        }
        return row
    }

    @Test
    fun accessibleMovesAndDragsAgreeAndRemovalCompactsRemainingSlots() {
        val drag = row()
        val actions = row()
        assertTrue(drag.move(TWO, FIRST))
        assertTrue(actions.earlier(TWO))
        assertTrue(actions.earlier(ONE))
        assertEquals(drag.filled, actions.filled)
        assertFalse(actions.earlier(FIRST))
        assertTrue(actions.later(FIRST))
        assertTrue(actions.remove(ONE))
        assertEquals(listOf("a", "b", "d"), actions.filled)
        assertFalse(actions.complete)
        assertTrue(actions.remove(ONE))
        assertTrue(actions.complete)
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val TWO = 2
        const val FOUR = 4
    }
}
