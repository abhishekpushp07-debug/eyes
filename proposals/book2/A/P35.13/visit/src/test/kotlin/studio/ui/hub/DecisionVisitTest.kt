package studio.ui.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.query.Decision
import studio.kernel.StoryInstant

class DecisionVisitTest {
    private val snapshot = TitleHistory.Snapshot(2, 3, 10)
    private val page = checkNotNull(TitleHistory.from(4, snapshot, { TitleHistory.Episode("e$it", null) }) {
        TitleHistory.Finished(snapshot, it, null)
    })
    private val shown = page.rows[1] as TitleHistory.Done
    private val item = Decision(" prompt ", " τ ", StoryInstant(3), true)
    private var active: DecisionVisit? = null
    private var reads = 0
    private var releases = 0

    private fun visit(
        row: TitleHistory.Row = shown,
        current: () -> DecisionVisit? = { active },
        release: () -> Unit = {},
        load: () -> DecisionsSheet.Selection? = { DecisionsSheet.Selection(shown, listOf(item)) },
    ): DecisionVisit = DecisionVisit(page, row, current, {
        reads++
        assertEquals(2, it)
        load()
    }, {
        releases++
        release()
    }).also { active = it }

    @Test fun leavingTheTitleClearsCachedRowsAndRollbackCannotRestoreThem() {
        val visit = visit()
        val rows = checkNotNull(visit.rows())
        assertEquals(item.chosen, rows.single().primaryChoice)
        assertSame(rows, visit.rows())
        active = null
        assertNull(visit.rows())
        active = visit
        assertNull(visit.rows())
        assertEquals(1, reads)
        assertEquals(1, releases)
    }

    @Test fun samePageAndRowWithANewSourceRetiresOnlyTheOldVisit() {
        val old = visit()
        checkNotNull(old.rows())
        val fresh = visit { DecisionsSheet.Selection(shown, emptyList()) }
        assertNull(old.rows())
        assertTrue(checkNotNull(fresh.rows()).isEmpty())
        assertEquals(2, reads)
        assertEquals(1, releases)
    }

    @Test fun forbiddenOrCopiedRowsNeverStartReplay() {
        for (row in listOf(page.rows[2], page.rows[3], shown.copy())) {
            assertNull(visit(row).rows())
        }
        assertEquals(0, reads)
        assertEquals(3, releases)
    }

    @Test fun missingAndForeignObservationsAreTerminal() {
        for (choice in listOf(null, DecisionsSheet.Selection(shown.copy(), listOf(item)))) {
            val visit = visit { choice }
            assertNull(visit.rows())
            assertNull(visit.rows())
        }
        assertEquals(2, reads)
        assertEquals(2, releases)
    }

    @Test fun changeDuringSelectionCannotPublishOrRetry() {
        val old = visit {
            assertNull(checkNotNull(active).rows())
            visit()
            DecisionsSheet.Selection(shown, listOf(item))
        }
        assertNull(old.rows())
        active = old
        assertNull(old.rows())
        assertEquals(1, reads)
        assertEquals(1, releases)
    }

    @Test fun explicitRetirementPrecedesCleanupAndSurvivesReentry() {
        val visit = visit(release = {
            val previous = checkNotNull(active)
            previous.retire()
            assertNull(previous.rows())
        })
        checkNotNull(visit.rows())
        visit.retire()
        visit.retire()
        assertNull(visit.rows())
        assertEquals(1, releases)
    }

    @Test fun retiringInsideCachedIdentityCheckCannotReturnTheOldFrame() {
        var withdraw = false
        val visit = visit(current = {
            if (withdraw) {
                assertNull(checkNotNull(active).rows())
                checkNotNull(active).retire()
            }
            active
        })
        checkNotNull(visit.rows())
        withdraw = true
        assertNull(visit.rows())
        assertEquals(1, releases)
    }

    @Test fun exceptionWithdrawsTheSourceBeforePropagating() {
        val visit = visit { error("unavailable") }
        assertThrows(IllegalStateException::class.java) { visit.rows() }
        assertNull(visit.rows())
        assertEquals(1, releases)
    }
}
