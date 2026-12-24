package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.ReadDwell
import studio.ui.phone.notify.ThreadReadState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Sparse IDs, restored marks and elapsed milliseconds are independent fixture inputs.
@Suppress("MagicNumber")
internal class BadgeRestoreTest {
    private val inbox = AppId("inbox")
    private val id = ThreadId("chat")
    private val restored = ThreadReadState(inbox, id, listOf(-1L, 0L, 2L, 7L), through = 0L)

    @Test
    fun latestCompleteSnapshotOwnsBothThreadAndAppTotals() {
        val second = ThreadReadState(inbox, ThreadId("other"), listOf(3L))
        val live = restored.copy(revealed = restored.revealed + 9L, through = 7L)
        val combined = Badges.counts(listOf(restored, second, live, live))
        assertEquals(mapOf(id to 1, second.thread to 1), combined.threads)
        assertEquals(mapOf(inbox to 2), combined.apps)
        val moved = live.copy(app = AppId("otherApp"))
        val routed = Badges.counts(listOf(restored, second, moved))
        assertEquals(mapOf(inbox to 1, moved.app to 1), routed.apps)
        assertEquals(routed.threads.values.sum(), routed.apps.values.sum())
    }

    @Test
    fun repeatedDeliveryIdsCountOnceEvenWhenReplayRunsBehindLiveUpdates() {
        val before = restored.copy(through = Long.MIN_VALUE)
        val adjacent = before.copy(revealed = listOf(-1L, 0L, 0L, 2L, 7L, 7L))
        val interleaved = before.copy(revealed = listOf(7L, -1L, 2L, 0L, 7L, 2L))
        for (state in listOf(before, adjacent, interleaved)) {
            assertEquals(3, Badges.counts(listOf(state)).apps[inbox])
            assertEquals(1, Badges.counts(listOf(state.copy(through = 2L))).threads[id])
        }
    }

    @Test
    fun aFreshVisitUsesTheSavedMarkAndStartsANewExposureDeadline() {
        val visible = restored.revealed.toSet()
        val first = ReadDwell(id).observe(0L, id, visible, restored.through)
        assertEquals(300L, first.state.nextDeadlineMs())
        val fresh = ReadDwell(id).observe(299L, id, visible, savedThrough = 2L)
        assertEquals(setOf(7L), fresh.state.sinceMs.keys)
        assertNull(fresh.state.observe(300L, id, visible, 2L).markThrough)
        assertEquals(7L, fresh.state.observe(599L, id, visible, 2L).markThrough)
        val reopened = ReadDwell(id).observe(600L, id, visible, savedThrough = 7L)
        assertNull(reopened.state.nextDeadlineMs())
    }
}
