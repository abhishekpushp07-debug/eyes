package studio.apps.chat

import studio.apps.chat.media.RevealedRides
import studio.apps.chat.media.RideRows
import studio.apps.chat.media.RideStatus
import studio.engine.world.Item
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Sequence numbers model interleaved shares, live updates and duplicate delivery.
@Suppress("MagicNumber")
class RideCardTest {
    @Test
    fun revealedPrefixUpdatesOneCardAndRewindRemovesItsFuture() {
        val rides = RevealedRides()
        val start = Item.Pill(1, null, SysEvent("ride.shared", mapOf("who" to "A", "status" to "Waiting")))
        val next = Item.Pill(2, null, SysEvent("ride.update", mapOf("who" to "A", "status" to "Here")))
        rides.consume(listOf(start))
        val original = checkNotNull(rides.card(start))
        assertEquals("Waiting", original.value.current.status)
        repeat(2) { rides.consume(listOf(start, next)) }
        assertEquals("Here", original.value.current.status)
        assertEquals(1, original.value.earlier.size)
        rides.consume(listOf(start))
        assertEquals(
            "Waiting",
            rides
                .card(start)
                ?.value
                ?.current
                ?.status,
        )
        rides.consume(emptyList())
        assertNull(rides.card(start))
    }

    private val notices = mutableListOf<Long>()
    private val rows = RideRows { _, event -> notices.add(event.sequence) }

    @Test
    fun updatesOnlyOneSenderAndKeepsThreeEarlierStatusesInReverseOrder() {
        val first = checkNotNull(rows.share("A", status(1)))
        val second = checkNotNull(rows.share("B", status(2)))
        val original = second.value
        for (seq in 3L..7L) assertTrue(rows.update("A", status(seq)))
        assertSame(original, second.value)
        assertEquals(status(7), first.value.current)
        assertEquals(listOf(status(6), status(5), status(4)), first.value.earlier)
        assertFalse(rows.update("A", status(7)))
        assertFalse(rows.update("A", status(1)))
        assertFalse(rows.update("unknown", status(8)))
        assertEquals((3L..7L).toList(), notices)
    }

    @Test
    fun aLaterShareLeavesThePreviousRowIntact() {
        val original = checkNotNull(rows.share("A", status(1)))
        val current = checkNotNull(rows.share("A", status(2)))
        assertNull(rows.share("A", status(1)))
        assertTrue(rows.update("A", status(3)))
        assertEquals(status(1), original.value.current)
        assertEquals(status(3), current.value.current)
    }

    private fun status(sequence: Long) = RideStatus(sequence, "12.00", "Update $sequence")
}
