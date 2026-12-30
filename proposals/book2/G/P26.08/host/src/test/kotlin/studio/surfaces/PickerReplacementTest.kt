package studio.surfaces

import java.nio.file.Files
import java.nio.file.NoSuchFileException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.apps.evidence.stackBoard
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.PickerJournal

internal class PickerReplacementTest {
    @get:Rule val folder = TemporaryFolder()

    private fun exercise(committed: Boolean, loseAck: Boolean) {
        val directory = Files.createDirectory(folder.root.toPath().resolve("journal"))
        PickerJournal(directory.resolve("stack"), "visit", setOf(3)).use { journal ->
            val host = StackBoard(journal)
            val board = host.board
            val source = stackBoard()
            var reads = 0
            var interrupt: (() -> Unit)? = null
            var frame = Any()
            fun StackBoard.View.read(): ReadingA11y.Reading? {
                val mounted = frame
                return gatherMounted({ frame === mounted }, { it }, Int::toString) { error("unexpected Send") }
            }
            assertTrue(board.install(board.prepare()!!) {
                reads++
                interrupt?.invoke()
                listOf("pin:a", "file:a")
            })
            val old = host.View()
            val find = old.read()!!.find!!
            val request = find()!!
            val first = old.Picker(request, source, "a", "X", true, true)
            val shown = first.whole!!
            // Eligibility succeeds, but the displayed panel disappears before the second offered() check.
            interrupt = first::dismiss
            assertNull(first.begin(shown))
            interrupt = null
            assertNull(journal.outstanding)
            assertSame(request, board.pending)
            assertEquals(3, reads)
            val picker = old.Picker(request, source, "a", "X", true, true)
            picker.expanded = true
            assertNull(first.begin(shown))
            assertNull(picker.begin(shown))
            assertEquals(3, reads)
            val file = picker.files.last()
            val child = picker.begin(file)!!
            val id = Identity("visit", 1)
            assertEquals(id, board.checkpoint(child)!!.id)
            assertEquals(4, reads)

            reads = 0
            frame = Any()
            assertTrue(board.install(board.prepare()!!) { error("retired provider") })
            val live = host.View()
            old.dispose()
            picker.dismiss()
            fun blocked() {
                assertFalse(journal.acknowledgeSubmission(id))
                assertFalse(host.receipt(id.copy(attempt = "other"), committed))
                assertNull(find())
                assertNull(first.begin(shown))
                assertNull(picker.begin(file))
                assertNull(live.Picker(request, source, "missing", "X", true, true).whole)
                assertNull(live.read())
                assertNull(board.find())
                assertNull(board.pending)
                assertSame(child, journal.outstanding)
                assertEquals(0, reads)
            }
            assertFalse(board.reconcile(child))
            blocked()
            val provider = {
                reads++
                listOf("file:a", "file:c")
            }
            fun install() = assertTrue(board.install(board.prepare()!!, provider))
            install()
            assertTrue(host.receipt(id, committed))
            assertFalse(board.receive(child, !committed))
            blocked()
            assertTrue(board.chips.isEmpty())
            if (loseAck) {
                val away = directory.resolveSibling("away")
                Files.move(directory, away)
                try {
                    assertThrows(NoSuchFileException::class.java) { board.reconcile(child) }
                    install()
                    blocked()
                } finally {
                    Files.move(away, directory)
                }
            }
            assertTrue(board.reconcile(child))
            assertFalse(board.reconcile(child))
            assertNull(journal.outstanding)
            assertEquals(if (committed) listOf("file:a") else emptyList(), board.chips)
            assertNull(board.pending)
            assertNull(board.find())
            assertEquals(0, reads)
            val stale = live.read()!!.find!!
            install()
            assertNull(stale())
            assertNull(board.find())
            assertEquals(1, reads)
            val fresh = live.read()!!.find!!
            assertEquals(2, reads)
            assertNull(board.pending)
            val next = fresh()!!
            assertNotSame(request, next)
            assertEquals(3, reads)
            val current = live.Picker(next, source, "a", "X", true, true)
            current.expanded = true
            assertNull(current.begin(shown))
            assertNull(current.begin(file))
            assertEquals(3, reads)
            assertNull(current.begin(current.whole!!))
            assertSame(next, board.pending)
            assertEquals(4, reads)
            val added = current.begin(current.files.first())!!
            assertEquals(id.copy(number = 2), board.checkpoint(added)!!.id)
            assertFalse(host.receipt(id, true))
            assertSame(added, journal.outstanding)
            assertTrue(board.receive(added, true))
            assertEquals("file:c", board.chips.last())
            assertEquals(5, reads)
        }
    }

    @Test fun declinedThenAccepted() = exercise(true, false)
    @Test fun declinedThenRefused() = exercise(false, false)
    @Test fun declinedThenAcceptedWithFailedAcknowledgement() = exercise(true, true)
    @Test fun declinedThenRefusedWithFailedAcknowledgement() = exercise(false, true)
}
