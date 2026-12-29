package studio.surfaces

import java.nio.file.Files
import java.nio.file.NoSuchFileException
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.apps.evidence.pin.StackPin.File
import studio.apps.evidence.pin.StackPin.Whole
import studio.apps.evidence.pin.StackPin.Writer
import studio.apps.evidence.stackBoard
import studio.surfaces.StackBoard.Companion.key
import studio.surfaces.cross.GatherBoard.Request
import studio.surfaces.cross.GatherBoard.SetOf
import studio.surfaces.cross.PickerJournal

internal class StackBoardTest {
    @get:Rule val folder = TemporaryFolder()
    private val directory get() = folder.root.toPath().resolve("journal")
    private lateinit var journal: PickerJournal
    private lateinit var attempt: StackBoard
    private lateinit var view: StackBoard.View
    private val board get() = attempt.board
    private val source = stackBoard()
    private val keys = listOf(Whole("a"), File("a"), File("b"), File("c")).map(::key)
    private var reads = 0

    @Before fun setup() {
        Files.createDirectory(directory)
        open()
    }

    private fun open() {
        journal = PickerJournal(directory.resolve("stack"), "trial", setOf(1, 3))
        attempt = StackBoard(journal)
        view = attempt.View()
    }

    @After fun close() = journal.close()

    private fun install(during: () -> Unit = {}) {
        assertTrue(board.install(board.prepare()!!) {
            reads++
            during()
            keys
        })
    }

    private fun read() = view.gather({ it }, Int::toString) { error("unexpected send") }
    private fun find() = read()!!.find!!()!!
    private fun picker(request: Request) = view.Picker(request, source, "a", "X", true, true).apply {
        expanded = true
    }

    private fun remove(removed: Boolean) {
        install()
        val seed = picker(find())
        assertTrue(board.receive(seed.begin(seed.whole!!)!!, true))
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
        assertFalse(board.reconcile(child))
        board.cancel(request)
        assertFalse(board.receive(request, true))
        assertSame(child, journal.outstanding)
        assertNull(before.begin(shown))
        assertNull(oldFind())
        assertNull(board.find())
        assertNull(read())
        assertNull(board.pending)
        assertEquals(listOf(keys.first()), board.chips)
        install()
        assertTrue(journal.receipt(child, removed))
        assertNull(board.find())
        assertNull(read())
        assertFalse(board.reconcile(request))
        assertSame(child, journal.outstanding)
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
        assertTrue(board.commit { it == SetOf(chosen.map(::key).toSet()) })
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
        assertSame(child, journal.outstanding)
        assertNull(board.pending)
        picker.dismiss()
        view = attempt.View()
        install()
        assertFalse(board.reconcile(child))
        assertFalse(board.receive(Writer.Attachment(choice), !committed))
        assertNull(read())
        assertNull(board.find())
        assertFalse(board.add(key(File("b"))))
        assertTrue(board.chips.isEmpty())
        assertTrue(board.receive(child, committed))
        assertNull(board.pending)
        assertNull(picker.begin(choice))
        assertEquals(atPress, reads)
        assertEquals(if (committed) listOf(key(choice)) else emptyList(), board.chips)
        val fresh = picker(find())
        val next = fresh.begin(fresh.files.first())!!
        assertFalse(board.receive(child, !committed))
        assertSame(next, journal.outstanding)
        assertTrue(board.receive(next, true))
        assertEquals(key(File("c")), board.chips.last())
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
        assertNull(journal.outstanding)
        val before = reads
        assertNull(old.begin(old.files.last()))
        assertEquals(before, reads)
        replace = false
        val live = picker(request)
        val child = live.begin(live.whole!!)!!
        assertTrue(board.receive(child, true))
        assertEquals(listOf(key(Whole("a"))), board.chips)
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
        assertEquals(listOf(key(File("a"))), board.chips)
    }

    @Test fun semanticRemovalAndPickerReserveTheSameWriterEvenAcrossDepartureOfTheReader() {
        install()
        val first = picker(find())
        assertTrue(board.receive(first.begin(first.files.last())!!, true))
        val reading = read()!!
        val child = reading.rows.single().remove()!!
        view.dispose()
        assertSame(child, journal.outstanding)
        assertFalse(board.reconcile(child))
        assertNull(board.find())
        assertTrue(board.receive(child, false))
        assertNull(board.pending)
        view = attempt.View()
        val live = picker(find())
        assertNull(live.begin(live.files.last()))
        assertNotNull(live.begin(live.whole!!))
    }

    private fun recover(removal: Boolean, committed: Boolean) {
        install()
        val first = picker(find())
        assertTrue(board.receive(first.begin(first.whole!!)!!, true))
        val stale = read()!!.find!!
        val request = stale()!!
        val panel = picker(request)
        val file = panel.files.last()
        val original = if (removal) board.beginRemove(keys.first())!! else panel.begin(file)!!
        val saved = board.checkpoint(original)!!
        assertEquals(if (removal) keys.first() else key(File("a")), saved.item)
        val atPress = reads
        board.cancel(request)
        view.dispose()
        assertFalse(board.reconcile(original))
        assertSame(original, journal.outstanding)
        journal.close()

        open()
        install()
        val rebound = journal.outstanding!!
        assertNotSame(original, rebound)
        assertEquals(saved, board.checkpoint(rebound))
        assertFalse(journal.receipt(original, committed))
        assertFalse(attempt.receipt(saved.id.copy(attempt = "other"), committed))
        assertFalse(attempt.receipt(saved.id.copy(number = 1), committed))
        assertNull(board.find())
        assertNull(read())
        // Resolving this stale source would fail because it does not name a stack.
        assertNull(view.Picker(request, source, "missing", "X", true, true).whole)
        assertTrue(attempt.receipt(saved.id, committed))
        assertFalse(attempt.receipt(saved.id, !committed))
        assertNull(board.find())
        assertNull(read())
        assertSame(rebound, journal.outstanding)
        journal.close()

        open()
        install()
        val child = journal.outstanding!!
        assertFalse(board.reconcile(rebound))
        assertFalse(board.receive(child, !committed))
        assertNull(board.find())
        assertNull(read())
        assertEquals(listOf(keys.first()), board.chips)
        assertTrue(board.reconcile(child))
        assertFalse(board.reconcile(child))
        val expected = when {
            !committed -> listOf(keys.first())
            removal -> emptyList()
            else -> listOf(keys.first(), key(File("a")))
        }
        assertEquals(expected, board.chips)
        assertNull(stale())
        assertNull(panel.begin(file))
        assertNull(board.pending)
        assertNull(journal.outstanding)
        assertEquals(atPress, reads)
        val next = picker(find())
        assertEquals(atPress + 2, reads)
        assertNull(next.begin(file))
        val nextChild = next.begin(next.files.first())!!
        assertEquals(3L, board.checkpoint(nextChild)!!.id.number)
        assertFalse(attempt.receipt(saved.id, committed))
        assertSame(nextChild, journal.outstanding)
        assertTrue(board.receive(nextChild, true))
    }

    @Test fun coldAttachmentRetainsPinAndFileWithEqualIds() = recover(false, true)
    @Test fun coldRefusedAttachmentRetainsOnlyThePin() = recover(false, false)
    @Test fun coldRemovalWaitsForTheExactAcknowledgement() = recover(true, true)
    @Test fun coldRefusedRemovalRetainsThePin() = recover(true, false)

    @Test fun acknowledgementFailureKeepsThePickerLockedAfterTheChipChanges() {
        install()
        val request = find()
        val fresh = picker(request)
        val child = fresh.begin(fresh.files.last())!!
        val atPress = reads
        val id = board.checkpoint(child)!!.id
        assertTrue(attempt.receipt(id, true))
        val offline = Files.move(directory, directory.resolveSibling("offline"))
        try {
            assertThrows(NoSuchFileException::class.java) { board.reconcile(child) }
            assertEquals(listOf(key(File("a"))), board.chips)
            assertSame(child, journal.outstanding)
            view = attempt.View()
            assertNull(picker(request).whole)
            assertNull(board.find())
            assertNull(read())
            assertFalse(board.receive(child, false))
        } finally {
            Files.move(offline, directory)
        }
        assertTrue(board.reconcile(child))
        assertNull(journal.outstanding)
        assertNull(board.pending)
        assertEquals(atPress, reads)
        assertEquals(listOf(key(File("a"))), board.chips)
        assertNotNull(picker(find()).whole)
    }
}
