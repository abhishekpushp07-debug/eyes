package studio.surfaces

import java.nio.file.Files
import java.nio.file.NoSuchFileException
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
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
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.Nothing
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.surfaces.cross.PickerJournal

internal class SessionStackTest {
    @get:Rule val folder = TemporaryFolder()
    private val directory get() = folder.root.toPath().resolve("journal")
    private val source = stackBoard()
    private val frame = SessionState(View(InteractionView(4, Presentation.TOOL)), DirectorState(), SessionStatus.PLAYING)
    private val actor = Actor(frame)
    private val session = TitleSession(actor)
    private val ui = mutableListOf<() -> Unit>()
    private lateinit var journal: PickerJournal
    private lateinit var stack: StackBoard
    private lateinit var view: StackBoard.View
    private val writer = SessionStack(session, 4, { journal }, ui::add)
    private val pin = Target.Pin(PinId("a"))
    private val file = Target.File(AssetId("a"))
    private var reads = 0
    private var during: () -> Unit = {}

    @Before fun setup() {
        Files.createDirectory(directory)
        open()
    }

    private fun open() {
        journal = PickerJournal(directory.resolve("stack"), "visit", setOf(0, 3))
        stack = StackBoard(journal)
        view = stack.View()
        assertTrue(stack.board.install(stack.board.prepare()!!) {
            reads++
            during()
            listOf("pin:a", "file:a")
        })
    }

    @After fun close() = journal.close()

    private fun read() = writer.gather(view, frame, { it }, Int::toString)

    private fun add(whole: Boolean) {
        val request = read()!!.find!!()!!
        val picker = view.Picker(request, source, "a", "X", true, true)
        picker.expanded = true
        val child = picker.begin(if (whole) picker.whole!! else picker.files.last())!!
        assertTrue(journal.board.receive(child, true))
    }

    private fun dispatch(vararg targets: Target): SessionStack.Send {
        val reading = read()!!
        val send = reading.send!!
        assertTrue(send())
        assertFalse(send())
        assertNull(reading.find!!())
        val call = actor.calls.last()
        assertSame(frame, call.expected)
        val input = Input.Submit(4, if (targets.isEmpty()) Nothing else SetOf(targets.toList()))
        assertEquals(input, call.input)
        val pending = writer.pending!!
        assertEquals(input, pending.input)
        assertFalse(writer.acknowledge(pending))
        return pending
    }

    @Test fun exactTypedSetSurvivesRemountAndLateActorResultAfterReopen() {
        add(true)
        add(false)
        val send = dispatch(file, pin)
        assertEquals(3L, send.id.number)
        val atPress = reads
        view.dispose()
        actor.calls.single().completed(true, null)
        assertNotNull(writer.pending)
        journal.close()
        open()
        assertEquals(send, writer.pending)
        assertNull(read())
        assertFalse(writer.receipt(send.copy(id = send.id.copy(attempt = "other")), true))
        assertFalse(writer.receipt(send.copy(input = Input.Submit(5, send.input.target)), true))
        assertFalse(writer.receipt(send.copy(input = Input.Submit(4, SetOf(listOf(pin)))), true))
        assertNull(journal.board.find())
        ui.single()()
        assertNull(writer.pending)
        assertTrue(journal.board.chips.isEmpty())
        assertNull(journal.board.prepare())
        assertEquals(atPress, reads)
        assertEquals(1, actor.calls.size)
    }

    @Test fun refusedFileRequiresNewReadingAndCannotSettleTheNextRemoveOrSend() {
        add(false)
        val old = dispatch(file)
        val atPress = reads
        actor.calls.single().completed(false, null)
        ui.single()()
        assertNull(writer.pending)
        assertEquals(listOf("file:a"), journal.board.chips)
        assertNull(journal.board.find())
        assertEquals(atPress, reads)
        val child = read()!!.rows.single().remove()!!
        val before = reads
        assertFalse(writer.acknowledge(old))
        assertFalse(writer.receipt(old, true))
        ui.single()()
        assertTrue(journal.receipt(child, false))
        assertNull(read())
        assertNull(journal.board.find())
        assertSame(child, journal.outstanding)
        assertTrue(journal.board.reconcile(child))
        assertNull(journal.board.find())
        assertEquals(before, reads)
        val next = dispatch(file)
        assertNotEquals(old.id, next.id)
        ui.single()()
        assertEquals(next, writer.pending)
        assertEquals(2, actor.calls.size)
    }

    @Test fun lostCallbackAndFailedAcknowledgementRecoverWithoutAnotherPlay() {
        add(true)
        val send = dispatch(pin)
        val atPress = reads
        journal.close()
        open()
        assertFalse(writer.acknowledge(send))
        assertTrue(writer.receipt(send, false))
        val offline = Files.move(directory, directory.resolveSibling("offline"))
        try {
            assertThrows(NoSuchFileException::class.java) { assertTrue(writer.acknowledge(send)) }
            assertNull(read())
        } finally {
            Files.move(offline, directory)
        }
        journal.close()
        open()
        assertFalse(writer.receipt(send, true))
        assertTrue(writer.acknowledge(send))
        assertFalse(writer.acknowledge(send))
        assertEquals(listOf("pin:a"), journal.board.chips)
        assertNull(journal.board.find())
        assertEquals(atPress, reads)
        assertNotNull(read()!!.find!!())
        assertEquals(atPress + 2, reads)
        assertEquals(1, actor.calls.size)
    }

    @Test fun emptyBoardSubmitsExplicitNothing() {
        dispatch()
        actor.calls.single().completed(true, null)
        ui.single()()
        assertNull(journal.board.prepare())
    }

    @Test fun equalReplacementInsideLookupCannotSubmitFromTheOldFrame() {
        add(true)
        val send = read()!!.send!!
        during = { actor.state.value = frame.copy() }
        assertFalse(send())
        assertNull(writer.pending)
        assertNull(read())
        assertTrue(actor.calls.isEmpty())
        assertEquals(listOf("pin:a"), journal.board.chips)
    }

    @Test fun equalReplacementDuringPublicationRetiresTheReading() {
        during = { actor.state.value = frame.copy() }
        assertNull(read())
        val before = reads
        assertNull(journal.board.find())
        assertEquals(before, reads)
    }

    @Test fun replacementDuringFindDoesNotLeaveARoamingRequestOrLiveControls() {
        add(true)
        val reading = read()!!
        during = { actor.state.value = frame.copy() }
        assertNull(reading.find!!())
        assertNull(journal.board.pending)
        val before = reads
        assertNull(reading.rows.single().remove())
        assertNull(reading.find())
        assertFalse(reading.send!!())
        assertNull(journal.outstanding)
        assertEquals(before, reads)
    }

    @Test fun replacementAfterPublicationBlocksAllActionsBeforeLookup() {
        add(true)
        val reading = read()!!
        actor.state.value = frame.copy()
        val before = reads
        assertNull(reading.rows.single().remove())
        assertNull(reading.find!!())
        assertFalse(reading.send!!())
        assertNull(journal.outstanding)
        assertEquals(before, reads)
    }

    @Test fun failedReadingOnNewFrameCannotAdoptAnOldPicker() {
        val request = read()!!.find!!()!!
        val picker = view.Picker(request, source, "a", "X", true, true)
        actor.state.value = frame.copy()
        val before = reads
        assertNull(writer.gather(view, actor.state.value, { it }, Int::toString))
        assertNull(picker.begin(picker.whole!!))
        view = stack.View()
        assertNull(view.Picker(request, source, "a", "X", true, true).whole)
        assertNull(journal.outstanding)
        assertEquals(before, reads)
    }

    @Test fun replacementWhileConfirmingThePickerCannotReserveAChild() {
        val request = read()!!.find!!()!!
        val picker = view.Picker(request, source, "a", "X", true, true)
        during = { actor.state.value = frame.copy() }
        assertNull(picker.begin(picker.whole!!))
        val before = reads
        assertNull(picker.begin(picker.whole!!))
        assertNull(journal.outstanding)
        assertEquals(before, reads)
    }
}
