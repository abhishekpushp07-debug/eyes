package studio.apps.chat

import studio.apps.chat.thread.ReadAnchor
import studio.apps.chat.thread.ReadTracking
import studio.apps.chat.thread.UnreadDivider
import studio.apps.chat.thread.unreadAfter
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class ReadTrackingTest {
    private val thread = ThreadId("read")
    private val items = (1L..10L).toList()
    private val unread = (4L..10L).toSet()

    @Test
    fun installedDividerStopsAtTheLastReadIncomingRowWithoutCountingHistory() {
        val incoming = listOf(-3, -2, 1, 3, 4, 5, 6, 7, 8, 9, 10)
        assertNull(unreadAfter(emptyList(), null))
        assertNull(unreadAfter(listOf(-3, -2), null))
        assertEquals(UnreadDivider(1L, 9), unreadAfter(incoming, null))
        assertEquals(UnreadDivider(3L, 8), unreadAfter(incoming, 2))
        assertEquals(UnreadDivider(4L, 7), unreadAfter(incoming, 3))
        assertEquals(UnreadDivider(10L, 1), unreadAfter(incoming, 9))
        assertNull(unreadAfter(incoming, 10))
        assertNull(unreadAfter(incoming, 11))
    }

    @Test
    fun sevenUnreadStayAnchoredAndOnlyDisplayedSequencesAreReported() {
        val visit = ReadTracking(thread, items, unread, null, false)
        assertEquals(ReadAnchor(4L, 1f / 3f), visit.anchor)
        assertEquals(UnreadDivider(4L, 7), visit.divider)
        val seen = setOf(4L, 5L, 6L, 11L)
        assertEquals(setOf(4L, 5L, 6L), visit.batch(seen, true, 300L).visible)
        assertTrue(visit.batch(seen, false, 301L).visible.isEmpty())
        assertEquals(UnreadDivider(4L, 7), visit.divider)
    }

    @Test
    fun repeatAndDisappearanceReachTheHostDwellPolicy() {
        val visit = ReadTracking(thread, items, unread, null, false)
        val observed = mutableListOf<Set<Long>>()
        val seen = setOf(4L, 5L)
        visit.report(visit.batch(seen, true, 0L)) { observed.add(it.visible) }
        visit.report(visit.batch(seen, true, 300L)) { observed.add(it.visible) }
        visit.report(visit.batch(emptySet(), true, 301L)) { observed.add(it.visible) }
        visit.report(visit.batch(setOf(11L), true, 310L, items.toSet() + 11L)) { observed.add(it.visible) }
        assertEquals(listOf(seen, seen, emptySet(), setOf(11L)), observed)
    }

    @Test
    fun explicitTargetCentersAndHighlightsOnlyOnce() {
        val visit = ReadTracking(thread, items, unread, 8L, true)
        assertEquals(ReadAnchor(8L, 0.5f), visit.anchor)
        assertEquals(8L, visit.takeHighlight())
        assertNull(visit.takeHighlight())
        val fitting = ReadTracking(thread, items, unread, null, true)
        assertEquals(ReadAnchor(10L, 1f), fitting.anchor)
        assertNull(ReadTracking(thread, items, unread, 99L, true).takeHighlight())
    }

    @Test
    fun historyIsAddressableButNeverUnreadAndCannotStartADwell() {
        val rows = listOf(-3L, -2L, -1L, 0L, 2L)
        val visit = ReadTracking(thread, rows, rows.toSet(), -2L, false)
        assertEquals(ReadAnchor(-2L, 0.5f), visit.anchor)
        assertEquals(-2L, visit.takeHighlight())
        assertNull(visit.takeHighlight())
        assertEquals(UnreadDivider(0L, 2), visit.divider)
        assertEquals(setOf(0L, 2L), visit.batch(rows.toSet(), true, 0L).visible)
        val history = rows.take(3).toSet()
        val initial = ReadTracking(thread, history.toList(), history, null, true)
        assertNull(initial.divider)
        assertEquals(ReadAnchor(-1L, 1f), initial.anchor)
        assertTrue(initial.batch(history, true, 300L).visible.isEmpty())
    }
}
