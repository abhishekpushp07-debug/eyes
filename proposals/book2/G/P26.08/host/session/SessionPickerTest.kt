package studio.surfaces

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
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.PickerJournal

internal class SessionPickerTest {
    @get:Rule val folder = TemporaryFolder()

    private fun replaceDuringClaim(committed: Boolean) {
        val initial = SessionState(View(InteractionView(4, Presentation.TOOL)), DirectorState(), SessionStatus.PLAYING)
        val actor = Actor(initial)
        val session = TitleSession(actor)
        val source = stackBoard()
        PickerJournal(folder.root.toPath().resolve("stack"), "visit", setOf(3)).use { journal ->
            val host = StackBoard(journal)
            val board = host.board
            val stack = SessionStack(session, 4, { journal }) { error("unexpected Send") }
            var view = host.View()
            var reads = 0
            var replace = false
            fun read() = stack.gather(view, session.state.value, { it }, Int::toString)
            val provider = {
                reads++
                if (replace) actor.state.value = initial.copy()
                listOf("pin:a", "file:a")
            }
            fun install() = assertTrue(board.install(board.prepare()!!, provider))
            install()
            val find = read()!!.find!!
            val request = find()!!
            val declined = view.Picker(request, source, "a", "X", true, true)
            val pin = declined.whole!!
            replace = true
            assertNull(declined.begin(pin))
            replace = false
            assertEquals(initial, session.state.value)
            assertNotSame(initial, session.state.value)
            assertNull(journal.outstanding)
            assertSame(request, board.pending)
            assertNull(read())
            assertNull(declined.begin(pin))
            assertEquals(3, reads)

            install()
            assertNull(find())
            assertNull(board.pending)
            val second = read()!!.find!!()!!
            assertNotSame(request, second)
            val picker = view.Picker(second, source, "a", "X", true, true)
            picker.expanded = true
            val file = picker.files.last()
            val child = picker.begin(file)!!
            val id = Identity("visit", 1)
            assertEquals(id, board.checkpoint(child)!!.id)
            assertEquals(6, reads)
            val blockedFind = board::find
            val former = view
            actor.state.value = initial.copy()
            val scheduled = board.prepare()!!
            view = host.View()
            former.dispose()
            fun blocked() {
                assertFalse(journal.acknowledgeSubmission(id))
                assertNull(read())
                assertNull(blockedFind())
                assertNull(picker.begin(file))
                assertNull(board.pending)
                assertSame(child, journal.outstanding)
                assertEquals(6, reads)
            }
            assertFalse(host.receipt(id.copy(number = 2), committed))
            assertFalse(board.reconcile(child))
            blocked()
            assertTrue(host.receipt(id, committed))
            assertFalse(board.receive(child, !committed))
            blocked()
            assertTrue(board.reconcile(child))
            assertNull(journal.outstanding)
            assertNull(blockedFind())
            actor.state.value = initial.copy(director = DirectorState(locked = true))
            assertNull(read())
            assertEquals(6, reads)

            actor.state.value = initial.copy()
            // An unlocked actor still cannot rebuild with the retired provider during a delayed handoff.
            assertNull(read())
            assertEquals(6, reads)
            assertTrue(board.install(scheduled, provider))
            val inventory = read()!!
            assertEquals(if (committed) listOf("file:a") else emptyList(), inventory.rows.map { it.label })
            // An old bare Find cannot borrow this publication, even before the host reinstalls equal evidence.
            actor.state.value = initial.copy()
            assertNull(inventory.find!!())
            assertNull(blockedFind())
            assertEquals(7, reads)
            install()
            val stale = read()!!.find!!
            val replacement = board.prepare()!!
            assertNull(stale())
            assertEquals(8, reads)
            assertTrue(board.install(replacement, provider))
            assertNull(stale())
            assertNull(board.pending)
            assertEquals(8, reads)
            val fresh = read()!!.find!!
            assertNull(blockedFind())
            assertEquals(9, reads)
            val last = fresh()!!
            assertNotSame(second, last)
            assertEquals(10, reads)
            val current = view.Picker(last, source, "a", "X", true, true)
            assertNull(current.begin(pin))
            val next = current.begin(current.whole!!)!!
            assertEquals(id.copy(number = 2), board.checkpoint(next)!!.id)
            assertFalse(host.receipt(id, committed))
            assertTrue(board.receive(next, true))
            assertEquals(11, reads)
            assertTrue(actor.calls.isEmpty())
        }
    }

    @Test fun acceptedChildAcrossEqualSessionFrames() = replaceDuringClaim(true)
    @Test fun refusedChildAcrossEqualSessionFrames() = replaceDuringClaim(false)
}
