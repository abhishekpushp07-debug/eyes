package studio.apps.chat

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.live.ConversationHost
import studio.apps.chat.live.ConversationVisit.History
import studio.apps.chat.live.DayBoundaries.Divider
import studio.apps.chat.live.DayBoundaries.Item
import studio.apps.chat.live.DayBoundaries.Position
import studio.engine.session.Intent
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.ThreadId

@Suppress("MagicNumber")
class ConversationHostTest {
    private val host = ConversationHost<String>()
    private val thread = ThreadId("room")
    private val other = ThreadId("elsewhere")
    private val person = ContactId("peer")
    private val roster = mapOf(thread to listOf(person))
    private val today = StoryDate(2032, 1, 1)
    private val tomorrow = StoryDate(2032, 1, 2)
    private val pill = Item(thread, Position(5, 2), today, "joined", true)
    private val mine = Item(thread, Position(6, 2), today, "sent", true)
    private val first = Item(thread, Position(6, 3), tomorrow, "received")
    private val last = first.copy(key = Position(6, Int.MAX_VALUE))

    private fun replace(
        playback: Long = 7,
        members: Map<ThreadId, List<ContactId>> = roster,
        history: History<String> = History(5, listOf(pill)),
        live: List<Item<String>> = listOf(mine, first, last),
        marks: Map<ThreadId, Int> = emptyMap(),
        incoming: Map<ThreadId, List<Int>> = mapOf(thread to listOf(3, Int.MAX_VALUE)),
    ) = host.replace(playback, 6, thread, members, today, listOf(history), live, marks, incoming)

    @Test fun midnightUsesRevealedIncomingIdsAndOnlyThisThreadsMark() {
        val visit = checkNotNull(replace(marks = mapOf(other to Int.MAX_VALUE, thread to 2)))
        val view = checkNotNull(visit.view(7))
        assertEquals(listOf(false, false, true, true), view.items.map { it.countsAsUnread })
        assertEquals(listOf(pill.key, first.key), view.dayStarts.toList())
        assertEquals(Divider(first.key, 2), view.unread)
        assertEquals(1, view.memberCount)
        assertNull(visit.read(7, mine.key))
        assertEquals(Intent.Read(thread, Int.MAX_VALUE, 7), visit.read(7, last.key))
        assertSame(view, visit.view(7))
    }

    @Test fun samePlaybackReplacementChangesHistoryAndRosterAndRetiresDelayedWork() {
        val old = checkNotNull(replace(marks = mapOf(thread to Int.MAX_VALUE)))
        assertNull(old.view(7)?.unread)
        val ending = pill.copy(payload = "closed")
        val next = checkNotNull(replace(members = mapOf(thread to emptyList()), history = History(5, closed = ending)))
        assertNull(old.view(7))
        old.leave()
        val view = checkNotNull(next.view(7))
        assertEquals(0, view.memberCount)
        assertEquals(listOf("closed", "sent", "received", "received"), view.items.map { it.payload })
        assertEquals(Divider(first.key, 2), view.unread)
        val corrected = checkNotNull(replace())
        assertNull(next.read(7, last.key))
        assertEquals("joined", corrected.view(7)?.items?.first()?.payload)
    }

    @Test fun onlyCurrentRevealedPositivePositionsCanFinishDwell() {
        val visit = checkNotNull(replace())
        for (key in listOf(pill.key, Position(6, 0), Position(6, 4), Position(6, Long.MAX_VALUE))) {
            assertNull(visit.read(7, key))
        }
        assertNull(visit.view(8))
        assertNull(visit.read(8, first.key))
        assertEquals(Intent.Read(thread, 2, 7), visit.read(7, mine.key))
        visit.leave()
        assertNull(visit.read(7, first.key))
        val fresh = checkNotNull(replace(8))
        assertNull(visit.view(7))
        assertEquals(Intent.Read(thread, 3, 8), fresh.read(8, first.key))
    }

    @Test fun invalidReplacementsClearSelectionBeforeValidation() {
        for (bad in listOf(emptyMap(), mapOf(thread to listOf(person, person)))) {
            val old = checkNotNull(replace())
            assertNull(replace(members = bad))
            assertNull(old.read(7, first.key))
        }
        for (mark in listOf(-1, 1, 4)) assertNull(replace(marks = mapOf(thread to mark)))
        for (ids in listOf(listOf(0), listOf(3, 3), listOf(4), listOf(3, 2))) {
            assertNull(replace(incoming = mapOf(thread to ids)))
        }
        assertNull(replace(incoming = mapOf(other to listOf(3))))
        val overflow = first.copy(key = Position(6, Long.MAX_VALUE))
        assertNull(replace(live = listOf(overflow), incoming = mapOf(thread to emptyList())))
    }

    @Test fun quietThreadKeepsOnlyHistoryAndNeverCarriesAReadMark() {
        val visit = checkNotNull(replace(live = emptyList(), incoming = emptyMap()))
        val view = checkNotNull(visit.view(7))
        assertEquals(listOf(pill.copy(countsAsUnread = false)), view.items)
        assertNull(view.unread)
        assertTrue(view.atEnd)
        assertNull(visit.read(7, pill.key))
    }
}
