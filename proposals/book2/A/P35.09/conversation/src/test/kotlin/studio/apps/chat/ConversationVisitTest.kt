package studio.apps.chat

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.live.ConversationVisit
import studio.apps.chat.live.ConversationVisit.History
import studio.apps.chat.live.DayBoundaries.Divider
import studio.apps.chat.live.DayBoundaries.Item
import studio.apps.chat.live.DayBoundaries.Position
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.ThreadId

@Suppress("MagicNumber")
class ConversationVisitTest {
    private val thread = ThreadId("room")
    private val members = mapOf(thread to listOf(ContactId("member")))
    private val yesterday = StoryDate(2031, 12, 31)
    private val today = StoryDate(2032, 1, 1)
    private val fixed = Item(thread, Position(2, 1), yesterday, "fixed", true)
    private val stub = fixed.copy(payload = "ending")
    private val incoming = Item(thread, Position(3, 1), today, "new", true)
    private val past = History(2, listOf(fixed))

    private fun visit(
        history: List<History<String>> = listOf(past),
        live: List<Item<String>> = emptyList(),
        mark: Position? = null,
        fit: Boolean = false,
    ) = ConversationVisit(3, thread, members, today, history, live, mark, fit)

    @Test fun correctedHistoryAndClosedEndingAreMutuallyExclusiveAndNeverUnread() {
        for (row in listOf(fixed, stub)) {
            val visit = visit(if (row == fixed) listOf(past) else listOf(History(2, closed = row)))
            val view = checkNotNull(visit.open(visit))
            assertEquals(listOf(row.copy(countsAsUnread = false)), view.items)
            assertEquals(setOf(row.key), view.dayStarts)
            assertNull(view.unread)
            assertTrue(view.atEnd)
            assertEquals(1, view.memberCount)
        }
        assertTrue(fixed.countsAsUnread)
        assertTrue(stub.countsAsUnread)
    }

    @Test fun replacementRequiresFreshSelectionEvenAtIdenticalPositions() {
        val old = visit(live = listOf(incoming), mark = incoming.key)
        val original = checkNotNull(old.open(old))
        val next = visit(listOf(History(2, closed = stub)), listOf(incoming))
        assertNull(old.open(next))
        assertNull(old.open(null))
        assertNull(next.open(old))
        val view = checkNotNull(next.open(next))
        assertEquals(listOf("ending", "new"), view.items.map { it.payload })
        assertEquals(listOf(stub.key, incoming.key), view.dayStarts.toList())
        assertEquals(Divider(incoming.key, 1), view.unread)
        assertFalse(view.atEnd)
        assertEquals("fixed", original.items.first().payload)
        assertNull(original.unread)
    }

    @Test fun silentEpisodeAndSameDateAcrossEpisodesAddNoExtraChip() {
        val first = fixed.copy(key = Position(1, 1), date = today)
        val visit = visit(listOf(History(1, listOf(first))), listOf(incoming), Position(1, Long.MAX_VALUE))
        val view = checkNotNull(visit.open(visit))
        assertEquals(setOf(first.key), view.dayStarts)
        assertEquals(Divider(incoming.key, 1), view.unread)
    }

    @Test fun staleOrMislabelledDayIsHeldButAnOldSeedMayRemainVisible() {
        val stale = incoming.copy(date = yesterday)
        for (line in listOf(fixed, stale, incoming.copy(thread = ThreadId("other")))) {
            val bad = visit(live = listOf(line))
            assertNull(bad.open(bad))
        }
        val seed = stale.copy(key = Position(3, 0))
        val visit = visit(live = listOf(seed, incoming))
        assertEquals(Divider(incoming.key, 1), visit.open(visit)?.unread)
    }

    @Test fun mixedPartialDuplicateOrWrongEpisodeArchiveIsHeldAsAWhole() {
        for (history in listOf(
            listOf(past.copy(closed = stub)), listOf(History<String>(2)), listOf(past, past),
            listOf(History(2, closed = incoming)), listOf(History(3, listOf(incoming))),
            listOf(History(1, listOf(fixed))), listOf(History(2, listOf(fixed, fixed))),
        )) {
            val bad = visit(history, listOf(incoming))
            assertNull(bad.open(bad))
        }
    }

    @Test fun mutableInputCannotRewriteTheSelectedVisitOrItsReadBoundary() {
        val history = mutableListOf(fixed)
        val last = incoming.copy(key = Position(3, Long.MAX_VALUE))
        val live = mutableListOf(incoming, last)
        val visit = visit(listOf(History(2, history)), live, incoming.key, fit = true)
        history.clear()
        live.clear()
        val view = checkNotNull(visit.open(visit))
        assertEquals(3, view.items.size)
        assertEquals(Divider(last.key, 1), view.unread)
        assertTrue(view.atEnd)
        assertSame(view, visit.open(visit))
    }
}
