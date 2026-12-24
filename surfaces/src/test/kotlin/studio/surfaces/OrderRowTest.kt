package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.cross.OrderRow
import studio.surfaces.cross.earlier
import studio.surfaces.cross.later

internal class OrderRowTest {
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

    @Test
    fun repeatedEvidenceRetainsDistinctKeysAcrossReorderAndRemoval() {
        val slots = row()
        assertTrue(slots.set(ONE, "a"))
        val moved = slots.identity(ONE)
        val kept = slots.identity(FIRST)
        assertTrue(slots.move(ONE, FIRST))
        assertEquals(moved, slots.identity(FIRST))
        assertEquals(kept, slots.identity(ONE))
        assertTrue(slots.remove(FIRST))
        assertEquals(kept, slots.identity(FIRST))
        assertEquals(FOUR, (FIRST until FOUR).map(slots::identity).distinct().size)
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val TWO = 2
        const val FOUR = 4
    }
}
