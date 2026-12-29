package studio.ui.hub

import org.junit.Assert.*
import org.junit.Test
import studio.engine.VisitProbe
import studio.engine.query.Decision
import studio.kernel.StoryInstant

class DecisionAnnouncementsTest {
    private val snapshot = TitleHistory.Snapshot(2, null, 4)
    private val page = checkNotNull(TitleHistory.from(2, snapshot, { TitleHistory.Episode("e$it", null) }) {
        TitleHistory.Finished(snapshot, it, null)
    })
    private val owner = page.rows[1] as TitleHistory.Done
    private var active: DecisionVisit? = null
    private var releases = 0
    private var checkOwner: () -> Unit = {}

    private fun sheet(
        source: VisitProbe = VisitProbe(),
        items: List<Decision>? = null,
        time: (StoryInstant) -> String = { "T${it.epochMinute}" },
    ): DecisionAnnouncements {
        val visit = DecisionVisit(page, owner, {
            checkOwner()
            active.takeIf { source.selected() }
        }, {
            DecisionsSheet.Selection(owner, items ?: source.select(it))
        }, {
            releases++
            source.retire()
        })
        active = visit
        return DecisionAnnouncements(visit, time)
    }

    @Test fun transitionReadsTheChosenLabelAndTimeoutExactlyOnceInDisplayOrder() {
        val source = VisitProbe()
        val view = sheet(source)
        assertEquals(2, view.count())
        assertNull(view.queue(-1))
        assertNull(view.queue(2))
        val spoken = (0..1).map {
            val ticket = checkNotNull(view.queue(it))
            List(3) { checkNotNull(view.next(ticket)) }.also {
                assertNull(view.next(ticket))
                assertFalse(view.cancel(ticket))
            }
        }
        assertEquals(listOf(listOf("T4", "a", " a "), listOf("T4", "b", "τ")), spoken)
        assertEquals(1, source.count())
        assertEquals(0, releases)
    }

    @Test fun withdrawalBeforeAnyPartPermanentlySilencesTheQueue() {
        for (step in 0..2) {
            val source = VisitProbe()
            val view = sheet(source)
            val ticket = checkNotNull(view.queue(1))
            repeat(step) { assertNotNull(view.next(ticket)) }
            source.withdraw()
            assertNull(view.next(ticket))
            source.restore()
            assertNull(view.next(ticket))
            assertNull(view.queue(0))
            assertNull(view.count())
            assertTrue(source.select(2).isEmpty())
            assertEquals(1, source.count())
            assertEquals(step + 1, releases)
        }
    }

    @Test fun interruptedAndReplacedReadsCannotConsumeTheNextOccurrence() {
        val item = Decision(" p ", " χ ", StoryInstant(7), false)
        val view = sheet(items = listOf(item, item))
        val old = checkNotNull(view.queue(0))
        assertEquals("T7", view.next(old))
        assertTrue(view.cancel(old))
        assertNull(view.next(old))
        val again = checkNotNull(view.queue(0))
        val last = checkNotNull(view.queue(1))
        assertFalse(view.cancel(again))
        assertNull(view.next(again))
        assertEquals(listOf("T7", " p ", " χ "), List(3) { view.next(last) })
    }

    @Test fun reopeningAnIdenticalTitleRejectsOldCallbacksAndRetiresOnlyTheOldSource() {
        val old = sheet()
        val ticket = checkNotNull(old.queue(0))
        val next = sheet()
        val current = checkNotNull(next.queue(0))
        assertNull(old.next(ticket))
        assertNull(next.next(ticket))
        assertFalse(next.cancel(ticket))
        old.close()
        assertEquals(1, releases)
        assertEquals("T4", next.next(current))
        next.close()
        next.close()
        assertNull(next.next(current))
        assertNull(next.count())
        assertEquals(2, releases)
    }

    @Test fun cancellingInsideTheClockFormatterCannotEmitOrReenter() {
        lateinit var view: DecisionAnnouncements
        lateinit var ticket: DecisionAnnouncements.Ticket
        view = sheet {
            assertNull(view.next(ticket))
            assertTrue(view.cancel(ticket))
            "late"
        }
        ticket = checkNotNull(view.queue(0))
        assertNull(view.next(ticket))
        assertNull(view.next(ticket))
        assertEquals(2, view.count())
    }

    @Test fun replacementDuringFormattingCannotExposeThePriorTime() {
        val view = sheet {
            active = null
            "late"
        }
        val ticket = checkNotNull(view.queue(1))
        assertNull(view.next(ticket))
        assertNull(view.count())
        assertEquals(1, releases)
    }

    @Test fun cancellingDuringIdentityCheckSuppressesThePendingChoice() {
        val view = sheet()
        val ticket = checkNotNull(view.queue(0))
        repeat(2) { assertNotNull(view.next(ticket)) }
        checkOwner = { assertTrue(view.cancel(ticket)) }
        assertNull(view.next(ticket))
        checkOwner = {}
        assertEquals(2, view.count())
        assertNull(view.next(ticket))
    }

    @Test fun failedFormattingDropsTheTicketAndNeverSkipsToThePrompt() {
        var calls = 0
        val view = sheet { if (++calls == 1) error("clock") else " " }
        val bad = checkNotNull(view.queue(0))
        assertThrows(IllegalStateException::class.java) { view.next(bad) }
        assertNull(view.next(bad))
        val blank = checkNotNull(view.queue(0))
        assertNull(view.next(blank))
        assertNull(view.next(blank))
        assertEquals(2, calls)
    }

    @Test fun emptyListIsDifferentFromARetiredVisit() {
        val view = sheet(items = emptyList()) { error("no clock") }
        assertEquals(0, view.count())
        assertNull(view.queue(0))
        view.close()
        assertNull(view.count())
        assertNull(view.queue(0))
        assertEquals(1, releases)
    }

    @Test fun invalidFocusDiscardsThePreviousTicketBeforeAnyRemainingPart() {
        val view = sheet()
        for (step in 0..2) for (outside in listOf(-1, 2)) {
            val ticket = checkNotNull(view.queue(0))
            repeat(step) { assertNotNull(view.next(ticket)) }
            assertNull(view.queue(outside))
            assertNull(view.next(ticket))
            assertFalse(view.cancel(ticket))
        }
        assertEquals(2, view.count())
    }

    @Test fun nestedFocusChangeDuringFormattingSuppressesTheInterruptedPart() {
        lateinit var view: DecisionAnnouncements
        view = sheet {
            assertNull(view.queue(-1))
            "stale"
        }
        val ticket = checkNotNull(view.queue(1))
        assertNull(view.next(ticket))
        assertFalse(view.cancel(ticket))
    }

    @Test fun lostFocusInsideSelectionCannotPublishTheOuterTicket() {
        val view = sheet()
        checkOwner = { assertNull(view.queue(-1)) }
        assertNull(view.queue(0))
        checkOwner = {}
        val fresh = checkNotNull(view.queue(1))
        assertEquals("T4", view.next(fresh))
    }
}
