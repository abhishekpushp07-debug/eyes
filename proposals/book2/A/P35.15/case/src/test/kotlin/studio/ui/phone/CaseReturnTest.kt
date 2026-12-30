package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.answer.FinalAnswer
import studio.surfaces.cross.CaseBoard
import studio.surfaces.cross.ExhibitTray
import studio.surfaces.cross.GatherBoard
import studio.ui.phone.lock.CaseReturn
import studio.ui.phone.lock.CaseReturn.Exhibits
import studio.ui.phone.lock.MidEpisodeReturn.*

internal class EmptyCaseReturnTest {
    @Test fun openingACardDoesNotRequirePlacingItBeforeRecap() {
        val key = "file:a"
        val board = CaseBoard("Q", "D", ExhibitTray(listOf(key)))
        val keys = mapOf(1 to key)
        val question = Question(emptyList(), emptyList())
        val saved = Saved(question = question)
        fun selected() = board.revision.takeIf { board.editable }
        fun capture() = CaseReturn.capture(saved, keys, board.revision, ::selected)
        fun read() = Exhibits(emptyList(), board.slots)

        assertTrue(board.open(key) { assertEquals(key, it) })
        assertTrue(board.editable)
        assertTrue(board.slots.isEmpty())
        assertNull(board.answer)
        assertNull(CaseReturn.capture(Saved(), keys, board.revision, ::selected))
        val back = checkNotNull(capture()) { "An open, empty case lost its recap" }
        assertEquals(question, back.resume(back.recap, ::read)?.question)
        assertEquals(listOf(key), board.tray)
        assertNull(board.answer)

        val unknown = checkNotNull(capture())
        assertNull(unknown.resume(unknown.recap) { null })
        val stale = checkNotNull(capture())
        assertTrue(board.place(key))
        val edit = checkNotNull(board.beginReturn(key))
        assertNull(capture())
        assertTrue(board.settle(edit, true))
        assertNull(stale.resume(stale.recap) { error("Read a replacement revision") })
        val fresh = checkNotNull(capture())
        assertEquals(question, fresh.resume(fresh.recap, ::read)?.question)
        assertNull(board.answer)

        val departing = checkNotNull(capture())
        assertTrue(board.depart())
        assertNull(capture())
        assertNull(departing.resume(departing.recap) { error("Read a closed board") })
    }
}

internal class CaseReturnTest {
    private val tray = ExhibitTray(listOf("pin:a", "file:b", "pin:c"), listOf("file:a"))
    private val board = CaseBoard("Q", "D", tray)
    private val keys = mutableMapOf(1 to "pin:a", 2 to "file:a", 3 to "file:b", 4 to "pin:c")
    private val placed = mutableListOf<Int?>(2, 1)
    private val gathered = mutableListOf(2)
    private val saved = Saved(listOf(Notice(1, true), Notice(2, false)), Question(gathered, placed))
    private var reads = 0
    private var owner = board

    init {
        check(board.place("pin:a"))
        val finder = board.Finder()
        check(finder.use(checkNotNull(finder.find()), "file:a"))
        check(board.move(1, 0))
    }

    private fun selected() = owner.revision.takeIf { owner.editable }
    private fun capture(state: Saved = saved) = CaseReturn.capture(state, keys, board.revision, ::selected)
    private fun read(): Exhibits {
        reads++
        return Exhibits(listOf("file:a"), board.slots)
    }

    @Test fun gatheredPaperAndSameNamedPinKeepTheirOwnSlotsThroughRecapAndFreshHold() {
        val back = checkNotNull(capture())
        assertEquals(listOf(1), back.recap.ids)
        assertNull(back.resume(Recap(back.recap.ids), ::read))
        assertEquals(0, reads)
        placed.reverse()
        gathered.clear()
        keys.clear()
        val playing = checkNotNull(back.resume(back.recap, ::read))
        assertEquals(Question(listOf(2), listOf(2, 1)), playing.question)
        assertNull(back.resume(back.recap, ::read))
        assertEquals(1, reads)
        assertEquals(listOf("file:b", "pin:c"), board.tray)
        val sent = mutableListOf<List<String>>()
        val answer = checkNotNull(board.answer)
        val bar = FinalAnswer(true, "Confirm") { board.answer }
        val hold = checkNotNull(bar.down(answer, 0, {}) { board.submit(answer) { sent.add(it.items) } })
        assertFalse(bar.advance(hold, 399))
        assertTrue(sent.isEmpty())
        assertTrue(bar.advance(hold, 400))
        assertEquals(listOf(listOf("file:a", "pin:a")), sent)
    }

    @Test fun malformedOrDifferentSelectionsNeverReplaceTheLiveOrder() {
        for (ids in listOf(emptyList(), listOf(2, 2), listOf(2, null, 1), listOf(2, 9))) {
            assertNull(capture(saved.copy(question = Question(gathered, ids))))
        }
        for (question in listOf(Question(gathered, listOf(1, 2)), Question(gathered, listOf(2)),
                Question(listOf(1), placed), Question(gathered, listOf(2, 3)))) {
            val back = checkNotNull(capture(saved.copy(question = question)))
            assertNull(back.resume(back.recap, ::read))
            assertNull(back.resume(back.recap) { error("replayed") })
        }
        for (invalid in listOf("file:a", "", "pin:", "file: ", "other:a")) {
            keys[1] = invalid
            assertNull(capture())
        }
        assertEquals(listOf("file:a", "pin:a"), board.slots)
        assertEquals(4, reads)
    }

    @Test fun pendingFindAndReturnRefuseBeforeLookupAndNeverReplayAfterSettlement() {
        val back = checkNotNull(capture())
        val finder = board.Finder()
        val request = checkNotNull(finder.find())
        assertNull(capture())
        assertNull(back.resume(back.recap, ::read))
        assertSame(request, finder.pending)
        finder.cancel(request)
        assertNull(back.resume(back.recap, ::read))
        val next = checkNotNull(capture())
        val edit = checkNotNull(board.beginReturn("pin:a"))
        assertNull(next.resume(next.recap, ::read))
        assertNull(finder.find())
        assertFalse(board.settle(GatherBoard.Removal(), false))
        assertNull(capture())
        assertTrue(board.settle(edit, false))
        assertNull(finder.pending)
        assertNull(next.resume(next.recap, ::read))
        assertEquals(0, reads)
        val fresh = checkNotNull(capture())
        assertNotNull(fresh.resume(fresh.recap, ::read))
        assertEquals(1, reads)
        assertNotNull(finder.find())
    }

    @Test fun withdrawalEqualReplacementAndDifferentOwnerInvalidateTheOriginalRecap() {
        val back = checkNotNull(capture())
        assertTrue(board.replace(ExhibitTray(listOf("pin:a"))))
        assertNull(capture())
        assertTrue(board.replace(tray))
        assertNull(back.resume(back.recap, ::read))
        val equal = checkNotNull(capture())
        assertTrue(board.replace(tray))
        assertNull(equal.resume(equal.recap, ::read))
        val other = checkNotNull(capture())
        owner = CaseBoard("Q", "D", tray)
        assertNull(other.resume(other.recap, ::read))
        assertEquals(0, reads)
    }

    @Test fun reentrantDismissalRetirementAndReplacementDuringLookupCannotMountPlay() {
        val back = checkNotNull(capture())
        assertNull(back.resume(back.recap) {
            assertNull(back.resume(back.recap, ::read))
            back.retire()
            read()
        })
        val next = checkNotNull(capture())
        assertNull(next.resume(next.recap) {
            read().also { assertTrue(board.replace(tray)) }
        })
        assertEquals(2, reads)
    }
}
