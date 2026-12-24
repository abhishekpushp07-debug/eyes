package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.ReadDwell
import studio.ui.phone.notify.ThreadReadState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class BadgesTest {
    private val app = AppId("app")
    private val thread = ThreadId("first")
    private val five = ThreadReadState(app, thread, listOf(1L, 3L, 5L, 9L, 12L))

    @Test
    fun onlyDisplayedItemsQualifyThenReopeningClearsTheRest() {
        val first = setOf(1L, 3L, 5L)
        val start = ReadDwell(thread).observe(0L, thread, first, 0L)
        assertNull(start.markThrough)
        assertEquals(300L, start.state.nextDeadlineMs())
        assertNull(start.state.observe(299L, thread, first, 0L).markThrough)
        val read = start.state.observe(300L, thread, first, 0L)
        assertEquals(5L, read.markThrough)
        assertNull(read.state.observe(301L, thread, first, 0L).markThrough)
        assertEquals(2, Badges.counts(listOf(five.copy(through = 5L))).threads[thread])
        val end = setOf(9L, 12L)
        val returnVisit = ReadDwell(thread).observe(500L, thread, end, 5L)
        val full = returnVisit.state.observe(800L, thread, end, 5L)
        assertEquals(12L, full.markThrough)
        assertEquals(0, Badges.counts(listOf(five.copy(through = 12L))).apps[app])
    }

    @Test
    fun exposureMustBeContinuousAndFocused() {
        val last = setOf(12L)
        val seen = ReadDwell(thread).observe(0L, thread, last, 0L)
        val left = seen.state.observe(200L, null, last, 0L)
        assertNull(left.state.nextDeadlineMs())
        val returned = left.state.observe(350L, thread, last, 0L)
        assertNull(returned.markThrough)
        val scrolled = returned.state.observe(500L, thread, emptySet(), 0L)
        assertNull(scrolled.state.observe(700L, thread, last, 0L).markThrough)
    }

    @Test
    fun historyDoesNotRaiseBadgesOrScheduleReadMarksBeforeTheFirstLiveReveal() {
        val history = ThreadReadState(app, thread, listOf(-3L, -2L, -1L))
        val cleared = Badges.counts(listOf(history))
        assertEquals(0, cleared.threads[thread])
        assertEquals(0, cleared.apps[app])
        val visible = history.revealed.toSet()
        val start = ReadDwell(thread).observe(0L, thread, visible, history.through)
        assertNull(start.state.nextDeadlineMs())
        assertNull(start.state.observe(300L, thread, visible, history.through).markThrough)
        val current = history.copy(revealed = history.revealed + listOf(0L, 1L))
        assertEquals(2, Badges.counts(listOf(current)).apps[app])
        val seen = start.state.observe(300L, thread, visible + 0L, current.through)
        val read = seen.state.observe(600L, thread, visible + 0L, current.through)
        assertEquals(0L, read.markThrough)
        assertEquals(1, Badges.counts(listOf(current.copy(through = read.state.sentThrough))).threads[thread])
    }

    @Test
    fun appTotalsAndRisingEdges() {
        val other = ThreadReadState(app, ThreadId("other"), listOf(6L, 7L))
        assertEquals(7, Badges.counts(listOf(five, other)).apps[app])
        assertFalse(Badges.animate(3, 2))
        assertFalse(Badges.animate(2, 2))
        assertTrue(Badges.animate(2, 3))
    }
}
