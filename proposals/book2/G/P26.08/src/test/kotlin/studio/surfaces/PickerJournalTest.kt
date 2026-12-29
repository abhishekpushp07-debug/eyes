package studio.surfaces

import java.io.EOFException
import java.io.UTFDataFormatException
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.surfaces.cross.GatherBoard
import studio.surfaces.cross.PickerJournal

internal class PickerJournalTest {
    @get:Rule val folder = TemporaryFolder()
    private val path get() = folder.root.toPath().resolve("picker")
    private var reads = 0

    private fun open(attempt: String = "trial") = PickerJournal(path, attempt, setOf(3))

    private fun mount(board: GatherBoard<String>, key: String = "b"): ReadingA11y<String> {
        assertTrue(board.install(board.prepare()!!) {
            reads++
            listOf("a", key)
        })
        return ReadingA11y(board)
    }

    private fun ReadingA11y<String>.read() = gather({ it }, Int::toString) { error("unexpected submit") }

    private fun ReadingA11y<String>.attach(key: String): Any {
        val request = read()!!.find!!()
        return beginUse(request!!, key) { eligible -> if (eligible()) Any() else null }!!
    }

    private fun recover(removal: Boolean, committed: Boolean) {
        val old = open().use { journal ->
            val board = journal.board
            val reader = mount(board)
            val first = reader.attach("a")
            assertEquals(1L, board.checkpoint(first)!!.id.number)
            assertTrue(board.receive(first, true))
            val child = if (removal) reader.read()!!.rows.single().remove()!! else reader.attach("b")
            assertSame(child, journal.outstanding)
            assertEquals(2L, board.checkpoint(child)!!.id.number)
            assertFalse(board.receive(first, true))
            assertNull(board.find())
            child
        }
        reads = 0
        val previous = open().use { journal ->
            val board = journal.board
            val child = journal.outstanding!!
            assertNotSame(old, child)
            assertEquals(listOf("a"), board.chips)
            assertEquals(removal, child is GatherBoard.Removal)
            assertNull(mount(board).read())
            assertFalse(board.reconcile(child))
            assertFalse(journal.receipt(old, committed))
            assertNull(board.find())
            assertNull(board.pending)
            assertTrue(journal.receipt(child, committed))
            assertFalse(journal.receipt(child, !committed))
            assertNull(mount(board).read())
            assertNull(board.find())
            assertEquals(0, reads)
            child
        }
        val expected = when {
            !committed -> listOf("a")
            removal -> emptyList()
            else -> listOf("a", "b")
        }
        open().use { journal ->
            val board = journal.board
            val child = journal.outstanding!!
            val reader = mount(board)
            assertFalse(board.reconcile(previous))
            assertFalse(board.receive(child, !committed))
            assertNull(reader.read())
            assertEquals(listOf("a"), board.chips)
            assertTrue(board.reconcile(child))
            assertNull(journal.outstanding)
            assertFalse(board.reconcile(child))
            assertNull(board.pending)
            assertEquals(expected, board.chips)
            assertEquals(0, reads)
            assertNotNull(reader.read()!!.find!!())
            assertEquals(2, reads)
        }
        open().use { journal ->
            val board = journal.board
            assertNull(journal.outstanding)
            assertNull(board.pending)
            assertEquals(expected, board.chips)
            val next = mount(board, "c").attach("c")
            assertEquals(3L, board.checkpoint(next)!!.id.number)
        }
    }

    @Test fun attachmentSurvivesBothReopens() = recover(false, true)
    @Test fun refusedAttachmentSurvivesBothReopens() = recover(false, false)
    @Test fun removalSurvivesBothReopens() = recover(true, true)
    @Test fun refusedRemovalSurvivesBothReopens() = recover(true, false)

    @Test fun delayedActivationCannotReplaceAReaderProviderOrNestedChild() {
        open().use { journal ->
            val board = journal.board
            var reader = mount(board)
            val first = board.find()!!
            assertNull(reader.beginUse(first, "a") { eligible ->
                assertTrue(eligible())
                assertTrue(board.install(board.prepare()!!) { listOf("a", "b") })
                Any()
            })
            assertNull(journal.outstanding)
            val next = board.find()!!
            assertNull(reader.beginUse(next, "a") { eligible ->
                assertTrue(eligible())
                reader = ReadingA11y(board)
                Any()
            })
            assertNull(journal.outstanding)
            assertNull(reader.beginUse(next, "a") { eligible -> next.takeIf { eligible() } })
            assertNull(reader.beginUse(next, "a") { eligible -> GatherBoard.Removal().takeIf { eligible() } })
            var nested: Any? = null
            assertNull(reader.beginUse(next, "a") { eligible ->
                assertTrue(eligible())
                nested = reader.beginUse(next, "b") { check -> Any().takeIf { check() } }
                Any()
            })
            assertSame(nested, journal.outstanding)
            assertTrue(board.receive(nested!!, true))
            assertEquals(listOf("b"), board.chips)
        }
    }

    @Test fun onlyOneWriterAndNoBypassThroughImmediateActions() {
        open().use { journal ->
            assertThrows(OverlappingFileLockException::class.java) { open() }
            val board = journal.board
            val reader = mount(board)
            assertFalse(board.add("a"))
            val request = board.find()!!
            assertNull(reader.use(request, "a"))
            assertFalse(board.attach(request, "a"))
            val child = reader.beginUse(request, "a") { eligible -> if (eligible()) Any() else null }!!
            assertFalse(board.receive(request, true))
            assertFalse(journal.receipt(request, false))
            assertSame(child, journal.outstanding)
            assertTrue(board.receive(child, true))
        }
        assertThrows(IllegalArgumentException::class.java) { open("foreign") }
        open().use { assertEquals(listOf("a"), it.board.chips) }
        val image = Files.readAllBytes(path)
        Files.write(path, image.copyOf(image.size - 1))
        assertThrows(EOFException::class.java) { open() }
    }

    @Test fun lostStorageDuringReceiptOrAcknowledgementKeepsTheChildLocked() {
        val directory = folder.newFolder("writer").toPath()
        val file = directory.resolve("picker")
        fun failWrite(action: () -> Unit) {
            val moved = Files.move(directory, directory.resolveSibling("offline"))
            try {
                assertThrows(NoSuchFileException::class.java) { action() }
            } finally {
                Files.move(moved, directory)
            }
        }
        PickerJournal(file, "trial", setOf(3)).use { journal ->
            val board = journal.board
            val reader = mount(board)
            val child = reader.attach("a")
            val before = reads
            failWrite { board.receive(child, true) }
            assertTrue(board.chips.isEmpty())
            assertFalse(board.reconcile(child))
            assertNull(board.find())
            assertTrue(journal.receipt(child, true))
            failWrite { board.reconcile(child) }
            assertEquals(listOf("a"), board.chips)
            assertSame(child, journal.outstanding)
            val applied = board.revision
            assertFalse(board.receive(child, false))
            assertNull(reader.read())
            assertNull(board.find())
            assertTrue(board.reconcile(child))
            assertEquals(applied, board.revision)
            assertEquals(before, reads)
            assertNull(journal.outstanding)
            assertNull(board.pending)
        }
        PickerJournal(file, "trial", setOf(3)).use { assertEquals(listOf("a"), it.board.chips) }
    }

    @Test fun failedReservationLeavesNoDispatchOrPartialImage() {
        open().use { journal ->
            val board = journal.board
            val reader = mount(board)
            assertTrue(board.receive(reader.attach("a"), true))
            val original = Files.readAllBytes(path)
            val huge = "x".repeat(65536)
            assertThrows(UTFDataFormatException::class.java) { mount(board, huge).attach(huge) }
            assertArrayEquals(original, Files.readAllBytes(path))
            assertNull(board.find())
            assertNull(journal.outstanding)
            assertFalse(folder.root.listFiles()!!.any { it.extension == "tmp" })
        }
        open().use {
            assertNull(it.outstanding)
            assertEquals(listOf("a"), it.board.chips)
        }
    }
}
