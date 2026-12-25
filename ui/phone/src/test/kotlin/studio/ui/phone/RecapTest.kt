package studio.ui.phone

import studio.kernel.StoryInstant
import studio.ui.phone.lock.Recap
import studio.ui.phone.notify.Arrival
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class RecapTest {
    private val seen = (1L..5L).map { Arrival(it, "thread", "A", "Line $it") }
    private val minute = StoryInstant(745L)

    @Test
    fun onlyMoreThanSixHoursNeedsTheLock() {
        for (away in listOf(-1L, 3_600_000L, 21_600_000L)) assertNull(Recap.after(away, minute, seen, null))
        val recap = assertNotNull(Recap.after(25_200_000L, minute, seen, null))
        assertEquals(minute, recap.minute)
        assertEquals(listOf(5L, 4L, 3L), recap.rows.map { it.row.seq })
        assertTrue(recap.rows.all { it.earlier })
    }

    @Test
    fun outstandingRowAppearsOnceAboveThreeDistinctEarlierRows() {
        val recap = assertNotNull(Recap.after(21_600_001L, minute, seen + seen, seen.last()))
        assertEquals(listOf(5L, 4L, 3L, 2L), recap.rows.map { it.row.seq })
        assertFalse(recap.rows.first().earlier)
        assertTrue(recap.rows.drop(1).all { it.earlier })
    }

    @Test
    fun theWaitingPlayerInputDoesNotTakeAnEarlierOrOutstandingSlot() {
        val unsent = Arrival(6L, "thread", "You", "", yourTurn = true)
        val recap = assertNotNull(Recap.after(21_600_001L, minute, seen + unsent, unsent))
        assertEquals(listOf(5L, 4L, 3L), recap.rows.map { it.row.seq })
        assertTrue(recap.rows.all { it.earlier })
    }
}
