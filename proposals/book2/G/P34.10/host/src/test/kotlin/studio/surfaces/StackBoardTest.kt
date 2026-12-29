package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.pin.StackPin.Choice
import studio.apps.evidence.pin.StackPin.File
import studio.apps.evidence.pin.StackPin.Whole
import studio.apps.evidence.pin.StackPin.Writer
import studio.apps.evidence.stackBoard
import studio.surfaces.cross.GatherBoard.Request
import studio.surfaces.cross.GatherBoard.SetOf

internal class StackBoardTest {
    private val writer = Writer()
    private val attempt = StackBoard(setOf(1, 3), writer)
    private val board = attempt.board
    private var view = attempt.View()
    private val source = stackBoard()
    private val keys = listOf(Whole("a"), File("a"), File("b"), File("c"))
    private var reads = 0

    private fun install(during: () -> Unit = {}) {
        assertTrue(board.install(board.prepare()!!) {
            reads++
            during()
            keys
        })
    }

    private fun read() = view.reader.gather({ it.toString() }, Int::toString) { error("unexpected send") }
    private fun find() = read()!!.find!!()!!
    private fun picker(request: Request) = view.Picker(request, source, "a", "X", true, true).apply {
        expanded = true
    }

    private fun remove(removed: Boolean) {
        install()
        assertTrue(board.add(keys.first()))
        val oldFind = read()!!.find!!
        val request = oldFind()!!
        val before = picker(request)
        val shown = before.files.last()
        val child = board.beginRemove(keys.first())!!
        val atPress = reads
        install { error("replaced") }
        view = attempt.View()
        val blocked = picker(request)
        assertNull(blocked.whole)
        assertTrue(blocked.files.isEmpty())
        assertFalse(writer.acknowledge(child))
        assertFalse(board.receive(Any(), true))
        assertNull(writer.revision)
        assertNull(before.begin(shown))
        assertNull(oldFind())
        assertNull(board.find())
        assertNull(read())
        assertNull(board.pending)
        assertEquals(listOf(keys.first()), board.chips)
        install()
        assertTrue(board.settle(child, removed))
        assertFalse(board.settle(child, !removed))
        assertNull(board.pending)
        assertEquals(if (removed) emptyList() else listOf(keys.first()), board.chips)
        assertNull(oldFind())
        assertNull(before.begin(shown))
        assertNull(blocked.begin(shown))
        assertEquals(atPress, reads)
        val next = picker(find())
        assertNull(next.begin(shown))
        val fresh = next.begin(next.files.last())!!
        assertEquals(File("a"), fresh.choice)
        assertTrue(board.receive(fresh, true))
        val chosen = if (removed) setOf(File("a")) else setOf(Whole("a"), File("a"))
        assertTrue(board.commit { it == SetOf(chosen) })
    }

    @Test fun removalReceiptDropsTheChipWithoutReplayingFind() = remove(true)
    @Test fun refusedRemovalRetainsTheChipWithoutReplayingFind() = remove(false)

    private fun attach(committed: Boolean) {
        install()
        val request = find()
        val picker = picker(request)
        val choice = picker.whole!!
        val child = picker.begin(choice)!!
        val atPress = reads
        assertSame(child, writer.pendingAttachment)
        assertNull(board.pending)
        picker.dismiss()
        view = attempt.View()
        install()
        assertFalse(writer.acknowledge(child))
        assertFalse(board.receive(Writer.Attachment(choice), !committed))
        assertNull(read())
        assertNull(board.find())
        assertFalse(board.add(File("b")))
        assertTrue(board.chips.isEmpty())
        assertTrue(board.receive(child, committed))
        assertNull(board.pending)
        assertNull(picker.begin(choice))
        assertEquals(atPress, reads)
        assertEquals(if (committed) listOf(choice) else emptyList(), board.chips)
        val fresh = picker(find())
        val next = fresh.begin(fresh.files.first())!!
        assertFalse(board.receive(child, !committed))
        assertSame(next, writer.pendingAttachment)
        assertTrue(board.receive(next, true))
        assertEquals(File("c"), board.chips.last())
    }

    @Test fun onlyTheExactAttachmentReceiptSurvivesRemount() = attach(true)
    @Test fun refusedAttachmentRestoresAnEmptyBoardAndNoFind() = attach(false)

    @Test fun remountDuringPickerLookupRequiresANewAction() {
        var replace = false
        install { if (replace) view = attempt.View() }
        val request = find()
        val old = picker(request)
        replace = true
        assertNull(old.begin(old.whole!!))
        assertSame(request, board.pending)
        assertNull(writer.pendingAttachment)
        val before = reads
        assertNull(old.begin(old.files.last()))
        assertEquals(before, reads)
        replace = false
        val live = picker(request)
        val child = live.begin(live.whole!!)!!
        assertTrue(board.receive(child, true))
        assertEquals(listOf(Whole("a")), board.chips)
    }

    @Test fun replacingOneSlotWithFilesOnlyRetiresItsWholePinBeforeLookup() {
        install()
        val request = find()
        val old = picker(request)
        val fresh = view.Picker(request, source, "a", "X", false, true)
        val before = reads
        assertNull(fresh.whole)
        assertNull(old.begin(old.whole!!))
        assertNull(old.begin(old.files.first()))
        assertEquals(before, reads)
        fresh.expanded = true
        val child = fresh.begin(fresh.files.last())!!
        assertTrue(board.receive(child, true))
        assertEquals(listOf(File("a")), board.chips)
    }

    @Test fun semanticRemovalAndPickerReserveTheSameWriterEvenAcrossDepartureOfTheReader() {
        install()
        assertTrue(board.add(File("a")))
        val reading = read()!!
        val child = reading.rows.single().remove()!!
        view.reader.dispose()
        assertNull(writer.revision)
        assertFalse(writer.acknowledge(child))
        assertNull(board.find())
        assertTrue(board.receive(child, false))
        assertNull(board.pending)
        view = attempt.View()
        val live = picker(find())
        assertNull(live.begin(live.files.last()))
        assertNotNull(live.begin(live.whole!!))
    }
}
