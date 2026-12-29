package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.chat.live.DayBoundaries.Activity
import studio.apps.chat.live.DayBoundaries.Divider
import studio.apps.chat.live.DayBoundaries.Entry
import studio.apps.chat.live.DayBoundaries.Item
import studio.apps.chat.live.DayBoundaries.Position
import studio.apps.chat.live.DayBoundaries.inbox
import studio.apps.chat.live.DayBoundaries.open
import studio.engine.query.DayBreaks
import studio.engine.query.TimelineRow
import studio.engine.world.SeasonChange
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.engine.world.SeasonRow
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId

@Suppress("MagicNumber")
class DayBoundariesTest {
    private val direct = ThreadId("direct")
    private val group = ThreadId("group")
    private val a = ContactId("a")
    private val b = ContactId("b")
    private val members = mapOf(group to listOf(a, b), direct to listOf(a))
    private val roster = SeasonRoster(setOf(a, b), members, members.keys)
    private val initial = checkNotNull(SeasonFacts.start(roster).getOrNull())

    private fun item(episode: Int, seq: Int, day: Int = episode, incoming: Boolean = true) =
        Item(direct, Position(episode, seq), StoryDate(2032, 1, day), seq, incoming)

    @Test
    fun thirdOpeningEndsAfterTwoDaysWithOneChipBetweenThemAndNoUnread() {
        val history = listOf(item(1, 1), item(1, 2), item(2, 1), item(2, 5))
        val view = checkNotNull(open(3, direct, initial.members, history))
        assertEquals(history, view.items)
        assertTrue(view.atEnd)
        assertNull(view.unread)
        assertEquals(listOf(Position(1, 1), Position(2, 1)), view.dayStarts.toList())
        assertEquals(1, view.items.drop(1).count { it.key in view.dayStarts })
    }

    @Test
    fun dayStartsMatchEngineAcrossSeedsMidnightAndSameDayEpisodes() {
        val history = listOf(item(1, -1), item(1, 2, 2), item(2, 1), item(2, 2, 4), item(2, 3, 4))
        val view = checkNotNull(open(2, direct, members, history))
        val expected = history.mapIndexedNotNull { i, item ->
            DayBreaks.before(history.getOrNull(i - 1)?.date, item.date, item.key.seq)?.let { item.key }
        }
        assertEquals(expected, view.dayStarts.toList())
        assertEquals(3, view.dayStarts.size)
        assertEquals(Divider(Position(2, 1), 3), view.unread)
    }

    @Test
    fun longKeysSurviveReadBoundaryOnAnOutgoingRow() {
        val first = item(2, 1).copy(key = Position(2, Int.MAX_VALUE.toLong() + 1))
        val sent = item(2, 2, incoming = false).copy(key = Position(2, Long.MAX_VALUE - 1))
        val last = item(2, 3).copy(key = Position(2, Long.MAX_VALUE))
        val rows = listOf(first, sent, last)
        assertEquals(Divider(first.key, 2), open(2, direct, members, rows)?.unread)
        assertEquals(Divider(last.key, 1), open(2, direct, members, rows, sent.key)?.unread)
        assertTrue(checkNotNull(open(2, direct, members, rows, last.key)).atEnd)
    }

    @Test
    fun yesterdayCannotSuppressTodayAndOnlyLiveIncomingCount() {
        val rows = listOf(
            item(1, 2), item(2, -1), item(2, 0), item(2, 1, incoming = false), item(2, 2), item(2, 4),
        )
        val view = checkNotNull(open(2, direct, members, rows, Position(1, Int.MAX_VALUE)))
        assertFalse(view.atEnd)
        assertEquals(Divider(Position(2, 2), 2), view.unread)
        assertEquals(4, rows.indexOfFirst { it.key == view.unread?.before })
    }

    @Test
    fun currentReadThroughMayFallBetweenIncomingRowsAndFitsStillShowDivider() {
        val rows = listOf(item(2, 2), item(2, 5), item(2, 8))
        val view = checkNotNull(open(2, direct, members, rows, Position(2, 4), allUnreadFit = true))
        assertEquals(Divider(Position(2, 5), 2), view.unread)
        assertTrue(view.atEnd)
        val next = checkNotNull(open(2, direct, members, rows, Position(2, 8)))
        assertNull(next.unread)
        assertTrue(next.atEnd)
        assertEquals(Divider(Position(2, 5), 2), view.unread)
    }

    @Test
    fun sixthOpeningReadsEachRoutesFactsAndPreservesOnlyItsMembershipPillInPlace() {
        val changes = listOf(3, 5).map { SeasonRow(it, group, SeasonChange.Removed(b)) }
        for (route in listOf(setOf(3), setOf(5), emptySet())) {
            val facts = checkNotNull(initial.afterEpisode(roster, changes, route).getOrNull())
            val history = (route + listOf(1, 7)).sorted().map { seq ->
                val row = if (seq in route) TimelineRow.PillRow(seq.toLong(), "member", "b")
                else TimelineRow.ActionRow(seq.toLong(), "x")
                Item(group, Position(5, seq), StoryDate(2032, 1, 5), row)
            }
            val view = checkNotNull(open(6, group, facts.members, history))
            assertEquals(if (route.isEmpty()) 2 else 1, view.memberCount)
            assertEquals(facts.members.getValue(group).size, view.memberCount)
            assertEquals(route.size, view.items.count { it.payload is TimelineRow.PillRow })
            history.forEachIndexed { i, row -> assertSame(row.payload, view.items[i].payload) }
            assertTrue(view.atEnd)
            assertNull(view.unread)
        }
    }

    @Test
    fun emptyKnownGroupOpensAtEndAndHiddenThreadDoesNotOpen() {
        val removals = listOf(a, b).mapIndexed { i, who -> SeasonRow(i + 1, group, SeasonChange.Removed(who)) }
        val facts = checkNotNull(initial.afterEpisode(roster, removals, setOf(1, 2)).getOrNull())
        val view = checkNotNull(open<Int>(6, group, facts.members, emptyList()))
        assertEquals(0, view.memberCount)
        assertTrue(view.atEnd)
        assertTrue(view.dayStarts.isEmpty())
        assertNull(open<Int>(6, ThreadId("hidden"), facts.members, emptyList()))
    }

    @Test
    fun sixDaysRemainOrderedAndDetachedAfterInputListChanges() {
        val history = (1..6).map { item(it, 1) }.toMutableList()
        val view = checkNotNull(open(6, direct, members, history))
        history.clear()
        assertEquals(6, view.dayStarts.size)
        assertEquals((1..6).map { Position(it, 1) }, view.items.map { it.key })
        assertEquals(Divider(Position(6, 1), 1), view.unread)
        assertTrue(view.items.last().key in view.dayStarts)
    }

    @Test
    fun inconsistentSnapshotsAreRejectedBeforeDisplay() {
        val one = item(2, 1)
        assertNull(open(2, direct, members, listOf(one, one)))
        assertNull(open(2, direct, members, listOf(one, item(1, 3))))
        assertNull(open(2, direct, members, listOf(item(3, 1))))
        assertNull(open(2, direct, members, listOf(one), Position(3, 1)))
        assertNull(open(2, group, members, listOf(one)))
        assertNull(open(2, direct, members, listOf(item(0, 1, 1))))
    }

    @Test
    fun latestEpisodeBeatsBusyHistoryAndIdleRowsKeepPreviewTimeAndManifestTies() {
        val quiet = Entry(group, Activity(Position(1, 900), StoryInstant(100), "a"))
        val recent = Entry(direct, Activity(Position(2, 1), StoryInstant(200), "b"))
        val empty1 = ThreadId("z")
        val empty2 = ThreadId("c")
        val visible = listOf(empty1, group, empty2, direct)
        val expected = listOf(recent, quiet, Entry(empty1), Entry(empty2))
        assertEquals(expected, inbox(3, visible, listOf(quiet, recent)))
        assertEquals(expected, inbox(4, visible, listOf(recent, quiet)))
    }

    @Test
    fun omittedPreviewKeepsEarlierLineAndActivityBreaksSameEpisodeTie() {
        val earlier = Entry(group, Activity(Position(1, 9), StoryInstant(100), "x"))
        val latest = Entry(group, Activity(Position(2, 2), StoryInstant(300), null))
        val other = Entry(direct, Activity(Position(2, 1), StoryInstant(300), "y"))
        val rows = checkNotNull(inbox(2, listOf(direct, group), listOf(latest, other, earlier)))
        assertEquals(Entry(group, Activity(Position(2, 2), StoryInstant(300), "x")), rows.first())
        assertEquals(other, rows.last())
    }

    @Test
    fun missingPreviewAndTimeRetainTheirPairWithoutDatingANewPreview() {
        val earlier = Entry(group, Activity(Position(1, 7), StoryInstant(50), "x"))
        val latest = Entry(group, Activity(Position(2, 1), null, null))
        val newLine = Entry(group, Activity(Position(3, 1), null, "y"))
        val retained = checkNotNull(inbox(3, listOf(group), listOf(latest, earlier)))
        assertEquals(Activity(Position(2, 1), StoryInstant(50), "x"), retained.single().latest)
        assertEquals(listOf(newLine), inbox(3, listOf(group), listOf(earlier, latest, newLine)))
    }

    @Test
    fun futureHiddenAndAmbiguousSummariesAreRejected() {
        val entry = Entry(direct, Activity(Position(2, 1), null, "x"))
        assertNull(inbox(1, listOf(direct), listOf(entry)))
        assertNull(inbox(2, listOf(group), listOf(entry)))
        assertNull(inbox(2, listOf(direct), listOf(entry, entry)))
        assertNull(inbox(2, listOf(direct, direct), emptyList()))
    }
}
