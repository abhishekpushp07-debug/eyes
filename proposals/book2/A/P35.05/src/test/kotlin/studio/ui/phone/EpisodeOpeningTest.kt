package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.ui.phone.lock.EpisodeOpening
import studio.ui.phone.lock.EpisodeOpening.Finished
import studio.ui.phone.lock.EpisodeOpening.Lexicon
import studio.ui.phone.lock.EpisodeOpening.Lock
import studio.ui.phone.lock.EpisodeOpening.Notice
import studio.ui.phone.lock.EpisodeOpening.Opened
import studio.ui.phone.lock.EpisodeOpening.PageKey
import studio.ui.phone.lock.EpisodeOpening.Tone

class EpisodeOpeningTest {
    private val labels = Lexicon("label-a", "label-b")
    private val first = Notice("n1", 80)
    private val page = PageKey(3, "p1")
    private val yesterday = Finished(3, "  E3 / Ω …  ", page)
    private val EpisodeOpening.lock get() = screen as Lock

    private fun opening(line: Boolean = true, chip: Boolean = true) =
        EpisodeOpening(4, "D4", yesterday, labels, first, line, chip)

    @Test
    fun thirdDayHasAnEarlierLineAndNoPage() {
        val entry = EpisodeOpening(3, "D3", Finished(2, "E2", null), labels, first)
        val shown = entry.lock
        assertEquals("D3", shown.storyDate)
        assertEquals("E2", shown.earlier?.line)
        assertEquals(Tone.Muted, shown.earlier?.tone)
        assertEquals(labels.earlier, shown.earlier?.label)
        assertNull(shown.chip)
        assertNull(entry.openPage(shown))
        assertSame(shown, entry.screen)
        assertNull(entry.advanceTo(79))
        assertEquals(first, entry.advanceTo(80))
    }

    @Test
    fun fourthDayOpensOnlyTheCommittedPageAndReturnsWithTheExactLine() {
        val entry = opening()
        val shown = entry.lock
        assertEquals("D4", shown.storyDate)
        assertEquals("  E3 / Ω …  ", shown.earlier?.line)
        assertEquals(Tone.Muted, shown.earlier?.tone)
        assertEquals(labels.page, shown.chip?.label)
        val visit = requireNotNull(entry.openPage(shown))
        assertEquals(PageKey(3, "p1"), visit.target)
        assertSame(visit, entry.screen)
        assertTrue(entry.back(visit))
        assertEquals(shown, entry.lock)
        assertNull(entry.advanceTo(79))
        assertSame(first, entry.advanceTo(80))
    }

    @Test
    fun arrivalLeavesTheRecapUntilTheNoticeIsOpened() {
        val entry = opening()
        val shown = entry.lock
        assertNull(entry.openNotice(shown))
        assertNull(shown.notice)
        assertNull(entry.advanceTo(79))
        assertEquals(first, entry.advanceTo(80))
        assertEquals(shown.copy(notice = first), entry.lock)
        assertNull(entry.openNotice(shown))
        assertNull(entry.advanceTo(80))
        val arrived = entry.lock
        assertSame(first, entry.openNotice(arrived))
        assertSame(Opened, entry.screen)
        assertNull(entry.openPage(arrived))
        assertNull(entry.openNotice(arrived))
        assertNull(entry.advanceTo(81))
    }

    @Test
    fun arrivalDuringReadingDoesNotInterruptOrDelay() {
        val entry = opening()
        val before = entry.lock
        val visit = requireNotNull(entry.openPage(before))
        assertEquals(80L, entry.advanceTo(80)?.storyMs)
        assertSame(visit, entry.screen)
        assertNull(entry.advanceTo(90))
        assertTrue(entry.back(visit))
        assertEquals(before.copy(notice = first), entry.lock)
        assertSame(first, entry.openNotice(entry.lock))
    }

    @Test
    fun hidingTheLineSurvivesAVisitAndArrival() {
        val entry = opening(line = false)
        assertNull(entry.lock.earlier)
        val visit = requireNotNull(entry.openPage(entry.lock))
        entry.advanceTo(80)
        assertTrue(entry.back(visit))
        assertNull(entry.lock.earlier)
        assertEquals(first, entry.lock.notice)
    }

    @Test
    fun disabledChipHasNoActionEvenWhenAPageExists() {
        for (line in listOf(true, false)) {
            val entry = opening(line, chip = false)
            assertEquals(line, entry.lock.earlier != null)
            assertNull(entry.lock.chip)
            assertNull(entry.openPage(entry.lock))
            assertSame(first, entry.advanceTo(80))
            assertNull(entry.openPage(entry.lock))
        }
    }

    @Test
    fun noFallbackToOlderResultsOrOtherEpisodesWithTheSamePageId() {
        for (day in listOf(1, 3, 5)) {
            val entry = EpisodeOpening(day, "D", yesterday, labels, first)
            assertEquals(Lock("D", null, null), entry.lock)
            assertSame(first, entry.advanceTo(80))
        }
        val stale = yesterday.copy(committedPage = PageKey(2, page.id))
        val entry = EpisodeOpening(4, "D4", stale, labels, first)
        assertNull(entry.openPage(entry.lock))
        assertEquals(yesterday.lastLine, entry.lock.earlier?.line)
    }

    @Test
    fun missingInputsNeverGenerateRecapTextOrAnUnlabelledAction() {
        val empty = Lock("D4", null, null)
        assertEquals(empty, EpisodeOpening(4, "D4", null, labels, first).lock)
        assertEquals(empty, EpisodeOpening(4, "D4", yesterday, Lexicon(" ", ""), first).lock)
        val gaps = Finished(3, " ", PageKey(3, ""))
        assertEquals(empty, EpisodeOpening(4, "D4", gaps, labels, first).lock)
    }

    @Test
    fun staleActionsCannotReopenTheChipOrDismissAnotherVisit() {
        val entry = opening()
        val original = entry.lock
        assertNull(entry.openPage(original.copy()))
        val firstVisit = requireNotNull(entry.openPage(original))
        assertTrue(entry.back(firstVisit))
        assertNull(entry.openPage(original))
        val nextVisit = requireNotNull(entry.openPage(entry.lock))
        assertFalse(entry.back(firstVisit))
        assertSame(nextVisit, entry.screen)
        assertTrue(entry.back(nextVisit))
    }

    @Test
    fun aLateClockSampleRetainsTheWrittenInstantAndCannotRedeliver() {
        val entry = opening()
        assertEquals(80L, entry.advanceTo(100)?.storyMs)
        assertNull(entry.advanceTo(20))
        assertNull(entry.advanceTo(80))
        val shown = entry.lock
        val visit = requireNotNull(entry.openPage(shown))
        assertNull(entry.openNotice(shown))
        assertTrue(entry.back(visit))
        assertNull(entry.openNotice(shown))
        assertSame(first, entry.openNotice(entry.lock))
    }
}
