package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.answer.FinalAnswer
import studio.surfaces.cross.CaseBoard
import studio.surfaces.cross.ExhibitTray
import studio.surfaces.cross.GatherBoard

internal class CaseBoardTest {
    private val cards = listOf("A", "B", "C", "D")
    private val exhibits = ExhibitTray(cards, listOf("D", "E"))
    private val board = CaseBoard("Q", "P", exhibits)

    @Test fun oneTwoOrThreeSlotsAlwaysSendOneClosedSequenceInTheirCurrentOrder() {
        for (size in 1..3) {
            val attempt = CaseBoard("Q", "P", exhibits)
            val sent = mutableListOf<List<String>>()
            assertNull(attempt.answer)
            for (key in cards.take(size)) assertTrue(attempt.place(key))
            assertFalse(attempt.place("A"))
            if (size > 1) assertTrue(attempt.move(size - 1, 0))
            val shown = requireNotNull(attempt.answer)
            assertTrue(attempt.submit(shown) {
                assertFalse(attempt.place("D"))
                assertFalse(attempt.submit(shown) { error("nested") })
                sent.add(it.items)
            })
            assertFalse(attempt.submit(shown) { error("duplicate") })
            assertEquals(listOf(listOf(cards[size - 1]) + cards.take(size - 1)), sent)
        }
    }

    @Test fun openDoesNotPlaceAndReturningTheMiddleClosesTheGap() {
        val opened = mutableListOf<String>()
        assertTrue(board.open("C") { opened.add(it) })
        assertFalse(board.open("E") { error("not in tray") })
        assertEquals(listOf("C"), opened)
        assertTrue(board.slots.isEmpty())
        cards.take(3).forEach { assertTrue(board.place(it)) }
        assertFalse(board.move(-1, 1))
        assertFalse(board.move(2, 3))
        val edit = requireNotNull(board.beginReturn("B"))
        assertTrue(board.settle(edit, true))
        assertEquals(listOf("A", "C"), board.slots)
        assertEquals(listOf("B", "D"), board.tray)
        assertFalse(board.settle(edit, false))
    }

    @Test fun remountTransfersFindActionsAndEqualVisibilityReplacementExpiresOldUse() {
        val old = board.Finder()
        val first = requireNotNull(old.find())
        val next = board.Finder()
        assertSame(first, next.pending)
        assertFalse(old.use(first, "E"))
        old.dispose()
        assertTrue(board.replace(exhibits))
        assertFalse(next.use(first, "E"))
        val fresh = requireNotNull(next.find())
        assertFalse(next.use(fresh, "F"))
        assertTrue(next.use(fresh, "E"))
        assertFalse(next.use(fresh, "D"))
        assertEquals(listOf("E"), board.slots)
        val edit = requireNotNull(board.beginReturn("E"))
        assertTrue(board.settle(edit, true))
        assertEquals(cards + "E", board.tray)
        assertTrue(board.place("E"))
        val request = requireNotNull(next.find())
        assertFalse(next.use(request, "E"))
        next.cancel(request)
        assertTrue(board.editable)
    }

    @Test fun onlyTheWritersTerminalReceiptReleasesTheBoardAndFindIsNeverQueued() {
        for (removed in listOf(false, true)) {
            val attempt = CaseBoard("Q", "P", exhibits)
            assertTrue(attempt.place("A"))
            assertTrue(attempt.place("B"))
            val previous = requireNotNull(attempt.answer)
            val edit = requireNotNull(attempt.beginReturn("A"))
            val finder = attempt.Finder()
            assertFalse(attempt.settle(GatherBoard.Removal(), true))
            assertFalse(attempt.depart())
            assertTrue(attempt.replace(ExhibitTray(cards, listOf("F"))))
            assertNull(attempt.beginReturn("B"))
            assertNull(attempt.answer)
            assertNull(finder.find())
            assertFalse(attempt.move(0, 1))
            assertFalse(attempt.place("C"))
            assertFalse(attempt.submit(previous) { error("pending") })
            assertTrue(attempt.settle(edit, removed))
            assertFalse(attempt.settle(edit, removed))
            assertEquals(if (removed) listOf("B") else listOf("A", "B"), attempt.slots)
            assertNull(finder.pending)
            val request = requireNotNull(finder.find())
            assertFalse(finder.use(request, "E"))
            assertTrue(finder.use(request, "F"))
            assertFalse(attempt.submit(previous) { error("old") })
        }
    }

    @Test fun withdrawalCannotSilentlyShortenOrRestoreAnOldPreview() {
        assertTrue(board.place("A"))
        assertTrue(board.place("B"))
        val old = requireNotNull(board.answer)
        assertTrue(board.replace(ExhibitTray(cards.drop(1))))
        assertTrue(board.slots.isEmpty())
        assertNull(board.answer)
        assertFalse(board.submit(old) { error("withdrawn") })
        assertTrue(board.replace(exhibits))
        assertEquals(listOf("A", "B"), board.slots)
        assertFalse(board.submit(old) { error("stale") })
        val fresh = requireNotNull(board.answer)
        assertFalse(board.submit(fresh) { false })
        assertFalse(board.submit(fresh) { error("must reconfirm") })
        val retry = requireNotNull(board.answer)
        assertThrows(IllegalStateException::class.java) { board.submit(retry) { error("unknown") } }
        assertFalse(board.editable)
        assertFalse(board.depart())
        assertFalse(board.replace(exhibits))
        assertFalse(board.submit(retry) { error("duplicate") })
    }

    @Test fun sharedHoldCannotCarryAcrossReorderingAndCompletesOnceAt400ms() {
        assertTrue(board.place("A"))
        assertTrue(board.place("B"))
        val bar = FinalAnswer(true, "Final", currentPreview = { board.answer })
        val sent = mutableListOf<List<String>>()
        var pulses = 0
        val first = requireNotNull(board.answer)
        assertFalse(bar.press(first) { error("tap") })
        val stale = requireNotNull(bar.down(first, 0, { fail() }) { error("edited") })
        assertTrue(board.move(0, 1))
        assertFalse(bar.advance(stale, 400))
        val shown = requireNotNull(board.answer)
        val hold = requireNotNull(bar.down(shown, 500, { pulses++ }) {
            board.submit(shown) { sent.add(it.items) }
        })
        assertFalse(bar.advance(hold, 899))
        assertTrue(bar.advance(hold, 900))
        assertFalse(bar.advance(hold, 901, released = true))
        assertEquals(listOf(listOf("B", "A")), sent)
        assertEquals(1, pulses)
    }
}
