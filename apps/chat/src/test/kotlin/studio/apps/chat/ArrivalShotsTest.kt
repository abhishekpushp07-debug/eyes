package studio.apps.chat

import studio.apps.chat.timeline.Arrival
import studio.apps.chat.timeline.ArrivalQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Frame strip, queue length and timing thresholds are contractual values.
@Suppress("MagicNumber")
class ArrivalShotsTest {
    @Test
    fun eightSameFrameRevealsScheduleFiveAndSettleAtTheSpecifiedTime() {
        val queue = ArrivalQueue()
        val batch = List(8) { queue.reveal(0, visible = true, history = false, outgoing = false) }
        val entries = batch.filterIsInstance<Arrival.Enter>()
        assertEquals(listOf(0L, 60L, 120L, 180L, 240L), entries.map { it.startsAtMs })
        assertEquals(3, batch.count { it == Arrival.Immediate })
        val first = entries.first()
        val strip = listOf(0L, 60L, 120L, 240L).map { first.progress(it) }
        assertEquals(listOf(0f, 1f / 3f, 2f / 3f, 1f), strip)
        assertEquals(0f, entries.last().progress(120L))
        assertEquals(Arrival.Immediate, queue.reveal(90, true, false, false))
        assertEquals(Arrival.Enter(91), queue.reveal(91, true, false, false))
    }

    @Test
    fun historyAndOffscreenNeverAnimateAndOutgoingUsesItsOwnPath() {
        val queue = ArrivalQueue()
        assertEquals(Arrival.Immediate, queue.reveal(0, false, false, false))
        assertEquals(Arrival.Immediate, queue.reveal(0, true, true, false))
        assertEquals(Arrival.SendFly, queue.reveal(0, true, false, true))
        assertTrue(queue.reveal(0, true, false, false) is Arrival.Enter)
    }
}
