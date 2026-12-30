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
import studio.surfaces.cross.GatherBoard.Install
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

    private enum class Switch { BEFORE_COPY, FIRST_ROW, HAS_NEXT }

    private fun retireProvider(at: Switch, committed: Boolean) {
        val initial = SessionState(View(InteractionView(4, Presentation.TOOL)), DirectorState(), SessionStatus.PLAYING)
        val actor = Actor(initial)
        val session = TitleSession(actor)
        PickerJournal(folder.root.toPath().resolve("retired"), "visit", setOf(3)).use { journal ->
            val host = StackBoard(journal)
            val board = host.board
            val stack = SessionStack(session, 4, { journal }) { error("unexpected Send") }
            var view = host.View()
            fun read() = stack.gather(view, session.state.value, { it }, Int::toString)
            val keys = listOf("pin:a", "file:a")
            var reads = 0
            var retiring = false
            var disposed = false
            lateinit var scheduled: Install
            lateinit var provider: () -> List<String>
            fun replace() {
                disposed = true
                retiring = false
                actor.state.value = initial.copy()
                if (at != Switch.HAS_NEXT) scheduled = board.prepare()!!
                view.dispose()
                view = host.View()
                if (at == Switch.FIRST_ROW) assertTrue(board.install(scheduled, provider))
            }
            provider = {
                reads++
                if (!retiring) keys else if (at == Switch.HAS_NEXT) object : List<String> by keys {
                    override fun iterator() = object : Iterator<String> {
                        override fun hasNext(): Boolean {
                            replace()
                            return true
                        }
                        override fun next(): String = error("read after reader disposal")
                    }
                } else {
                    if (at == Switch.BEFORE_COPY) replace()
                    object : AbstractList<String>() {
                        override val size get() = keys.size.also { check(!disposed) { "read disposed size" } }
                        override fun get(index: Int): String {
                            check(!disposed) { "read disposed row" }
                            replace()
                            return keys[index]
                        }
                    }
                }
            }
            assertTrue(board.install(board.prepare()!!, provider))
            val stale = read()!!.find!!
            retiring = true
            assertNull(stale())
            assertEquals(initial, session.state.value)
            assertNotSame(initial, session.state.value)
            assertNull(board.pending)
            assertNull(stale())
            if (at == Switch.BEFORE_COPY) {
                assertNull(read())
                assertTrue(board.install(scheduled, provider))
            }
            assertEquals(2, reads)
            val request = read()!!.find!!()!!
            val picker = view.Picker(request, stackBoard(), "a", "X", true, true)
            val child = picker.begin(picker.whole!!)!!
            val id = board.checkpoint(child)!!.id
            val next = board.prepare()!!
            assertTrue(board.install(next, provider))
            val blocked = board::find
            assertFalse(journal.acknowledgeSubmission(id))
            assertFalse(board.reconcile(child))
            assertNull(blocked())
            assertNull(read())
            assertTrue(host.receipt(id, committed))
            assertFalse(journal.acknowledgeSubmission(id))
            assertNull(read())
            assertNull(blocked())
            assertSame(child, journal.outstanding)
            assertEquals(5, reads)
            assertTrue(board.reconcile(child))
            assertNull(blocked())
            val current = read()!!
            assertEquals(if (committed) listOf("pin:a") else emptyList(), current.rows.map { it.label })
            assertNull(stale())
            assertNull(blocked())
            assertNull(board.pending)
            assertEquals(6, reads)
            assertNotSame(request, current.find!!()!!)
            assertEquals(7, reads)
            assertTrue(actor.calls.isEmpty())
        }
    }

    @Test fun readerSwitchDuringHasNext() = retireProvider(Switch.HAS_NEXT, true)
    @Test fun delayedProviderDisposesBeforeCopy() = retireProvider(Switch.BEFORE_COPY, false)
    @Test fun equalProviderReinstallsDuringCopy() = retireProvider(Switch.FIRST_ROW, true)

    @Test fun acceptedChildAcrossEqualSessionFrames() = replaceDuringClaim(true)
    @Test fun refusedChildAcrossEqualSessionFrames() = replaceDuringClaim(false)
}
