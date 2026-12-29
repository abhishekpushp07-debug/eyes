package studio.ui.hub

import org.junit.Assert.*
import org.junit.Test
import studio.engine.query.Decision
import studio.kernel.StoryInstant

class TitleSheetsTest {
    private fun history(): TitleHistory {
        val snapshot = TitleHistory.Snapshot(2, 3, 20)
        return checkNotNull(TitleHistory.from(4, snapshot, { TitleHistory.Episode("e$it", "d$it") }) {
            TitleHistory.Finished(snapshot, it, "end$it")
        })
    }

    private val page = history()
    private val hub = TitleSheets()
    private var binding = checkNotNull(hub.replace(page))
    private val releases = mutableListOf<String>()
    private val reads = mutableListOf<Int>()

    private fun tap(
        row: TitleHistory.Row,
        choice: String,
        selected: () -> Boolean = { true },
        duringRead: () -> Unit = {},
        onRelease: () -> Unit = {},
        captured: TitleSheets.Binding = binding,
    ) = hub.open(captured, row, selected, { number ->
        reads.add(number)
        duringRead()
        val item = Decision("q$number", choice, StoryInstant(number.toLong()), false)
        DecisionsSheet.Selection(row as TitleHistory.Done, listOf(item))
    }, {
        releases.add(choice)
        onRelease()
    })

    @Test fun replacementWithdrawsBeforeAnyReadAndRejectsDelayedOldTaps() {
        val old = checkNotNull(tap(page.rows[1], "old"))
        val replacement = history()
        assertEquals(page.rows, replacement.rows)
        binding = checkNotNull(hub.replace(replacement))
        assertEquals(listOf("old"), releases)
        assertNull(old.rows())
        val fresh = checkNotNull(tap(replacement.rows[1], "new"))
        for (row in listOf(page.rows[1], replacement.rows[2], replacement.rows[3])) {
            assertNull(tap(row, "invalid"))
        }
        assertEquals("new", fresh.rows()!!.single().primaryChoice)
        assertEquals(listOf(2), reads)
        assertEquals(listOf("old", "invalid", "invalid", "invalid"), releases)
    }

    @Test fun switchingEpisodesRetiresCachedAnswersAndLateDismissalCannotAffectNewSheet() {
        val old = checkNotNull(tap(page.rows[1], "second"))
        assertEquals("second", old.rows()!!.single().primaryChoice)
        val next = checkNotNull(tap(page.rows[0], "first"))
        old.retire()
        assertNull(old.rows())
        assertEquals("first", next.rows()!!.single().primaryChoice)
        hub.replace(null)
        assertNull(next.rows())
        assertNull(tap(page.rows[0], "phone"))
        assertEquals(listOf(2, 1), reads)
        assertEquals(listOf("second", "first", "phone"), releases)
    }

    @Test fun departureAndRollbackDuringReplayCannotRestoreTheOriginalVisit() {
        val old = checkNotNull(tap(page.rows[1], "old", duringRead = {
            hub.replace(null)
            binding = checkNotNull(hub.replace(page))
        }))
        assertNull(old.rows())
        assertEquals(listOf("old"), releases)
        assertEquals("fresh", tap(page.rows[1], "fresh")!!.rows()!!.single().primaryChoice)
        assertEquals(listOf(2, 2), reads)
    }

    @Test fun aNewerTapInRetirementTakesPrecedence() {
        var nested: DecisionVisit? = null
        tap(page.rows[1], "old", onRelease = { nested = tap(page.rows[1], "latest") })
        assertNull(tap(page.rows[0], "interrupted"))
        assertEquals(listOf("old", "interrupted"), releases)
        assertEquals("latest", nested!!.rows()!!.single().primaryChoice)
        assertEquals(listOf(2), reads)
    }

    @Test fun failedCleanupReleasesThePendingSelectorToo() {
        tap(page.rows[0], "old", onRelease = { error("close") })
        assertThrows(IllegalStateException::class.java) { tap(page.rows[1], "pending") }
        assertEquals(listOf("old", "pending"), releases)
        assertEquals("fresh", tap(page.rows[0], "fresh")!!.rows()!!.single().primaryChoice)
        assertEquals(listOf(1), reads)
    }

    @Test fun exactSamePageMustRejectDelayedTap() {
        val original = binding
        val row = page.rows.first()
        val stale = checkNotNull(tap(row, "old"))
        hub.replace(null)
        binding = checkNotNull(hub.replace(page))
        val fresh = checkNotNull(tap(row, "new"))
        assertNull(stale.rows())
        assertNull(tap(row, "late", captured = original))
        val foreign = checkNotNull(TitleSheets().replace(page))
        assertNull(tap(row, "foreign", captured = foreign))
        assertTrue(reads.isEmpty())
        assertEquals(listOf("old", "late", "foreign"), releases)
        assertEquals("new", fresh.rows()!!.single().primaryChoice)
    }

    @Test fun nestedSuccessorSurvivesThrowingOldCleanup() {
        lateinit var last: DecisionVisit
        val initial = tap(page.rows.first(), "old", onRelease = {
            last = checkNotNull(tap(page.rows.first(), "last"))
            error("previous")
        })!!
        assertThrows(IllegalStateException::class.java) { tap(page.rows[1], "pending") }
        assertNull(initial.rows())
        assertEquals(listOf("old", "pending"), releases)
        assertEquals("last", last.rows()!!.single().primaryChoice)
        assertEquals(listOf(1), reads)
        hub.replace(null)
        assertEquals(listOf("old", "pending", "last"), releases)
    }

    @Test fun replacementDuringCleanupInvalidatesTheInterruptedBinding() {
        tap(page.rows.first(), "old", onRelease = { binding = checkNotNull(hub.replace(page)) })
        assertNull(hub.replace(history()))
        assertEquals("new", tap(page.rows[1], "new")!!.rows()!!.single().primaryChoice)
        assertEquals(listOf("old"), releases)
    }
}
