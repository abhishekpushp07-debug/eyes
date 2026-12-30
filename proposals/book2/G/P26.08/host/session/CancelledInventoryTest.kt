package studio.surfaces

import java.nio.file.Files
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.apps.evidence.stackBoard
import studio.engine.session.Actor
import studio.engine.session.DirectorState
import studio.engine.session.InteractionView
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.View
import studio.script.model.ir.Presentation
import studio.surfaces.cross.PickerJournal

internal class CancelledInventoryTest {
    @get:Rule val folder = TemporaryFolder()

    private fun afterRefusal(sendAgain: Boolean) {
        val frame = SessionState(View(InteractionView(4, Presentation.TOOL)), DirectorState(), SessionStatus.PLAYING)
        val actor = Actor(frame)
        val root = folder.root.toPath()
        PickerJournal(root.resolve("journal"), "visit", setOf(3)).use { journal ->
            val board = journal.board
            val host = StackBoard(journal)
            var view = host.View()
            lateinit var send: SessionStack.Send
            val cancelled = CancellationException("view removed")
            val stack = SessionStack(TitleSession(actor), 4, { journal }) { reserved ->
                send = reserved
                { accepted ->
                    assertFalse(accepted)
                    view.dispose()
                    throw cancelled
                }
            }
            var reads = 0
            var interrupt = false
            assertTrue(board.install(board.prepare()!!) {
                reads++
                if (interrupt) throw cancelled
                listOf("pin:a", "file:a")
            })
            fun read() = stack.gather(view, frame, { it }, Int::toString)
            val picker = view.Picker(read()!!.find!!()!!, stackBoard(), "a", "X", true, true)
            assertTrue(board.receive(picker.begin(picker.whole!!)!!, true))
            val original = read()!!.send!!
            assertTrue(original())
            val call = actor.calls.single()
            val image = StackSave.image(send, call.input, false, emptyList(), emptyList(), byteArrayOf(0)) { emptyList() }
            val slot = Files.write(root.resolve("slot"), checkNotNull(image))
            reads = 0
            assertSame(cancelled, assertThrows(CancellationException::class.java) { call.completed(false, null) })
            view = host.View()
            assertFalse(stack.acknowledge(send))
            assertNull(read())
            assertTrue(stack.receipt(StackSave.read(send, slot) { emptyList() }!!))
            assertFalse(original())
            assertNull(read())
            assertEquals(send, stack.pending)
            assertTrue(stack.acknowledge(send))
            assertFalse(stack.acknowledge(send))
            assertNull(board.find())
            assertEquals(0, reads)

            val interrupted = read()!!
            interrupt = true
            assertSame(cancelled, assertThrows(CancellationException::class.java) {
                if (sendAgain) assertFalse(interrupted.send!!()) else assertNull(interrupted.find!!())
            })
            interrupt = false
            assertNull(board.pending)
            assertNull(stack.pending)
            assertFalse(interrupted.send!!())
            assertNull(interrupted.find!!())
            assertNull(interrupted.rows.single().remove())
            assertEquals(2, reads)
            assertEquals(1, actor.calls.size)
            val fresh = read()!!
            assertEquals(listOf("pin:a"), fresh.rows.map { it.label })
            assertNull(board.pending)
            assertSame(fresh.find!!()!!, board.pending)
            assertEquals(4, reads)
        }
    }

    @Test fun interruptedSendCannotRedispatchAfterRefusal() = afterRefusal(true)
    @Test fun interruptedFindRetiresTheWholeReadingAfterRefusal() = afterRefusal(false)
}
