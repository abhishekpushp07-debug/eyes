package studio.surfaces

import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.apps.evidence.stackBoard
import studio.engine.session.Actor
import studio.engine.session.CheckpointActor
import studio.engine.session.SaveHealth
import studio.engine.session.decode as checkpoint
import studio.engine.session.encode as payload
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
    private val writer = SessionStack(session, 4, { journal }, ::reserve)
    private val slot get() = directory.resolveSibling("slot")
    private val prior = listOf(Input.Choose(1, 7))
    private val chosen = Input.Choose(4, 0)
    private var durable: StackSlot? = null
    private lateinit var operation: StackSlot.Operation
    private val reservations = mutableListOf<SessionStack.Send>()
    private val results = mutableListOf<Pair<SessionStack.Send, Boolean>>()
    private val pin = Target.Pin(PinId("a"))
    private val file = Target.File(AssetId("a"))
    private var reads = 0
    private var during: () -> Unit = {}

    // The synthetic external writer keeps the actor response separate from the installed slot.
    private fun reserve(send: SessionStack.Send): (Boolean) -> Unit {
        reservations.add(send)
        durable?.let { operation = checkNotNull(it.reserve(2, send)) }
        return { accepted ->
            results.add(send to accepted)
            ui.add {
                val saved = load(send)
                if (saved != null && writer.receipt(saved)) assertTrue(writer.acknowledge(send))
            }
        }
    }

    private fun encode(inputs: List<Input.Choose>): ByteArray =
        ByteBuffer.allocate(inputs.size * 8).apply {
            inputs.forEach { putInt(it.interaction).putInt(it.option) }
        }.array()

    private fun decode(bytes: ByteArray): List<Input>? {
        if (bytes.size % 8 != 0) return null
        val reader = ByteBuffer.wrap(bytes)
        return List(bytes.size / 8) { Input.Choose(reader.int, reader.int) }
    }

    private fun image(send: SessionStack.Send, accepted: Boolean = true): ByteArray {
        val after = if (accepted) prior + chosen else prior
        return StackSave.image(send, actor.calls.last().input, accepted, prior, after, encode(after), ::decode)!!
    }

    private fun install(bytes: ByteArray) {
        val temp = Files.write(slot.resolveSibling("prepared"), bytes)
        Files.move(temp, slot, ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun load(send: SessionStack.Send) = StackSave.read(send, slot, ::decode)

    private fun saveResult() {
        val (send, accepted) = results.single()
        install(image(send, accepted))
    }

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
        assertEquals(reservations.last(), pending)
        assertSame(reservations.last().input, call.input)
        return reservations.last()
    }

    @Test fun exactTypedSetSurvivesRemountAndLateActorResultAfterReopen() {
        add(true)
        add(false)
        val send = dispatch(file, pin)
        assertEquals(3L, send.id.number)
        val atPress = reads
        view.dispose()
        actor.calls.single().completed(true, null)
        saveResult()
        assertNotNull(writer.pending)
        journal.close()
        open()
        assertEquals(send, writer.pending)
        assertNull(read())
        assertNull(load(send.copy(id = send.id.copy(attempt = "other"))))
        assertNull(load(send.copy(input = Input.Submit(5, send.input.target))))
        assertNull(load(send.copy(input = Input.Submit(4, SetOf(listOf(pin))))))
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
        saveResult()
        ui.single()()
        assertNull(writer.pending)
        assertEquals(listOf("file:a"), journal.board.chips)
        assertNull(journal.board.find())
        assertEquals(atPress, reads)
        val child = read()!!.rows.single().remove()!!
        val before = reads
        assertFalse(writer.acknowledge(old))
        assertFalse(writer.receipt(load(old)!!))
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
        install(image(send, false))
        assertTrue(writer.receipt(load(send)!!))
        val offline = Files.move(directory, directory.resolveSibling("offline"))
        try {
            assertThrows(NoSuchFileException::class.java) { assertTrue(writer.acknowledge(send)) }
            assertNull(read())
        } finally {
            Files.move(offline, directory)
        }
        journal.close()
        open()
        install(image(send))
        assertFalse(writer.receipt(load(send)!!))
        assertTrue(writer.acknowledge(send))
        assertFalse(writer.acknowledge(send))
        assertEquals(listOf("pin:a"), journal.board.chips)
        assertNull(journal.board.find())
        assertEquals(atPress, reads)
        assertNotNull(read()!!.find!!())
        assertEquals(atPress + 2, reads)
        assertEquals(1, actor.calls.size)
    }

    @Test fun earlyActorResultAndUninstalledSlotCannotFreeTheWriter() {
        add(true)
        val send = dispatch(pin)
        val atPress = reads
        actor.calls.single().completed(true, null)
        Files.write(slot.resolveSibling("prepared"), image(send))
        ui.single()()
        assertNull(load(send))
        assertFalse(writer.acknowledge(send))
        journal.close()
        open()
        assertEquals(send, writer.pending)
        assertNull(read())
        assertNull(journal.board.find())
        saveResult()
        assertTrue(writer.receipt(load(writer.pending!!)!!))
        assertNull(read())
        journal.close()
        open()
        assertTrue(writer.acknowledge(send))
        assertNull(journal.board.prepare())
        assertEquals(atPress, reads)
        assertEquals(1, actor.calls.size)
    }

    @Test fun lostActorResultRecoversFromOneInstalledImageWithoutLookupOrReplay() {
        add(false)
        val send = dispatch(file)
        install(image(send))
        val atPress = reads
        journal.close()
        open()
        val recovered = SessionStack(session, 4, { journal }) { error("No new dispatch") }
        val pending = recovered.pending!!
        assertNotSame(send.input, pending.input)
        val saved = load(pending)!!
        assertTrue(recovered.receipt(saved))
        assertFalse(recovered.receipt(saved))
        assertTrue(recovered.acknowledge(pending))
        assertFalse(writer.acknowledge(send))
        assertEquals(atPress, reads)
        assertEquals(1, actor.calls.size)
    }

    @Test fun wrongReferencePrefixOrUnrelatedEqualInputCannotIssueProof() {
        add(false)
        val send = dispatch(file)
        val input = actor.calls.single().input
        val after = prior + chosen
        assertNull(StackSave.image(send, send.input.copy(), true, prior, after, encode(after), ::decode))
        for (invalid in listOf(prior, listOf(chosen), prior + chosen + chosen, listOf(chosen, chosen),
            prior + Input.Choose(6, 0), prior + Input.Choose(4, -1))) {
            assertNull(StackSave.image(send, input, true, prior, invalid, encode(invalid), ::decode))
        }
        assertNull(StackSave.image(send, input, false, prior, after, encode(after), ::decode))
        assertNull(StackSave.image(send, input, true, prior, prior + input, encode(after)) { prior + input })
        val wrongChoice = encode(prior + Input.Choose(4, 1))
        assertNull(StackSave.image(send, input, true, prior, after, wrongChoice, ::decode))
        assertFalse(writer.acknowledge(send))
    }

    @Test fun changedOrIncompleteSaveCannotSettleEitherOutcome() {
        add(true)
        val send = dispatch(pin)
        val atPress = reads
        for (accepted in listOf(true, false)) {
            val bytes = image(send, accepted)
            for (size in bytes.indices) {
                Files.write(slot, bytes.copyOf(size))
                assertNull(load(send))
            }
            for (i in bytes.indices) {
                val damaged = bytes.clone()
                damaged[i] = damaged[i].inc()
                Files.write(slot, damaged)
                assertNull(load(send))
            }
            install(bytes)
            val wrong = send.copy(input = Input.Submit(4, SetOf(listOf(file))))
            assertNull(load(wrong))
            assertNull(load(send.copy(id = send.id.copy(number = 8))))
            assertNull(load(send.copy(input = send.input.copy(saved = true))))
            assertNull(StackSave.read(send, slot) { null })
            assertNull(StackSave.read(send, slot) { prior + Input.Choose(4, 1) })
            assertFalse(writer.acknowledge(send))
            assertNull(read())
        }
        assertEquals(atPress, reads)
    }

    @Test fun laterCheckpointCanReplaceTheFirstOfferWithoutLosingTheAcceptedChoice() {
        add(true)
        val send = dispatch(pin)
        val atPress = reads
        val after = prior + chosen
        val save = StackSave.Writer.capture(2, 7, send, actor.calls.single().input, true, prior, after)!!
        assertTrue(save.offer(2, 7, encode(after), ::decode))
        val bytes = encode(after + Input.Choose(9, 1))
        assertTrue(save.offer(2, 8, bytes, ::decode))
        bytes.fill(0)
        assertFalse(save.install(7, slot))
        assertNull(load(send))
        journal.close()
        open()
        assertFalse(writer.acknowledge(send))
        assertNull(journal.board.find())
        assertTrue(save.install(8, slot))
        assertFalse(save.install(8, slot))
        assertTrue(writer.receipt(load(send)!!))
        assertNull(journal.board.find())
        assertTrue(writer.acknowledge(send))
        assertNull(journal.board.prepare())
        assertEquals(atPress, reads)
        assertEquals(1, actor.calls.size)
    }

    @Test fun laterIdenticalChoiceCannotTurnARefusalIntoAnAcceptance() {
        add(false)
        val send = dispatch(file)
        val atPress = reads
        val save = StackSave.Writer.capture(2, 7, send, send.input, false, prior, prior)!!
        assertTrue(save.offer(2, 9, encode(prior + chosen), ::decode))
        assertTrue(save.install(9, slot))
        journal.close()
        open()
        val saved = load(send)!!
        assertFalse(saved.accepted)
        assertTrue(writer.receipt(saved))
        assertNull(read())
        assertTrue(writer.acknowledge(send))
        assertEquals(listOf("file:a"), journal.board.chips)
        assertNull(journal.board.find())
        assertEquals(atPress, reads)
        assertNotNull(read()!!.find!!())
        assertEquals(1, actor.calls.size)
    }

    @Test fun wrongRunStaleRevisionAndDivergentSuccessorsCannotReplaceTheLastGoodOffer() {
        val send = dispatch()
        val after = prior + chosen
        val save = StackSave.Writer.capture(2, 9, send, send.input, true, prior, after)!!
        val later = after + Input.Choose(8, 1)
        assertFalse(save.offer(2, 8, encode(after)) { error("predecessor") })
        assertTrue(save.offer(2, 9, encode(later), ::decode))
        for ((run, version) in listOf(3 to 10L, 2 to 9L, 2 to 8L)) {
            assertFalse(save.offer(run, version, encode(later)) { error("stale decode") })
        }
        for (bad in listOf(after, after + chosen, listOf(chosen, chosen), prior + Input.Choose(4, 1))) {
            assertFalse(save.offer(2, 10, encode(bad), ::decode))
        }
        assertTrue(save.offer(2, 10, encode(later), ::decode))
        assertFalse(save.install(9, slot))
        assertTrue(save.install(10, slot))
        assertFalse(save.offer(2, 11, encode(later), ::decode))
        assertNotNull(load(send))
    }

    @Test fun decoderCannotRollBackANewerOfferOrResurrectARetiredWriter() {
        val send = dispatch()
        val save = StackSave.Writer.capture(2, 1, send, send.input, false, prior, prior)!!
        val bytes = encode(prior)
        assertFalse(save.offer(2, 1, bytes) {
            assertTrue(save.offer(2, 2, bytes, ::decode))
            decode(it)
        })
        assertFalse(save.install(1, slot))
        assertFalse(save.offer(2, 3, bytes) {
            save.retire()
            decode(it)
        })
        assertFalse(save.install(2, slot))
        assertFalse(save.install(3, slot))
        assertFalse(save.offer(2, 4, bytes, ::decode))
        assertFalse(writer.acknowledge(send))
    }

    @Test fun failedInstallLeavesTheWriterReservedUntilTheSameOfferCommits() {
        val send = dispatch()
        val atPress = reads
        val save = StackSave.Writer.capture(2, 1, send, send.input, false, prior, prior)!!
        assertTrue(save.offer(2, 1, encode(prior), ::decode))
        assertThrows(NoSuchFileException::class.java) { save.install(1, slot.resolve("missing")) }
        assertFalse(writer.acknowledge(send))
        assertNull(journal.board.find())
        assertTrue(save.install(1, slot))
        assertTrue(writer.receipt(load(send)!!))
        assertTrue(writer.acknowledge(send))
        assertEquals(atPress, reads)
        assertEquals(1, actor.calls.size)
    }

    @Test fun emptyBoardSubmitsExplicitNothing() {
        dispatch()
        actor.calls.single().completed(true, null)
        saveResult()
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
    private fun restored(send: SessionStack.Send, progress: Int, expected: List<Input>): StackSave {
        return checkNotNull(StackSave.read(send, slot) { bytes ->
            val value = checkNotNull(checkpoint(bytes))
            assertEquals(progress to expected, value)
            value.second
        })
    }

    @Test fun actorConflatesCapturesAndKeepsTheNewestUnacknowledgedProgressAcrossTwoHostChanges() = runBlocking {
        val storage = StackSlot(slot) { checkpoint(it)?.second }
        durable = storage
        add(false)
        val send = dispatch(file)
        val atPress = reads
        val after = prior + chosen
        val io = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val health = mutableListOf<SaveHealth>()
        val save = CheckpointActor(this, io, frame, operation, 2) { health.add(it) }
        try {
            assertTrue(operation.record(2, actor.calls.single().input, true, prior, after) { save.advance(after, 1) })
            actor.calls.single().completed(true, null)
            assertFalse(operation.reconcile(writer))
            assertFalse(writer.acknowledge(send))
            assertNull(storage.reserve(3, send))
            journal.close()
            open()
            assertNull(journal.board.find())
            save.advance(after, 2)
            save.advance(after, 2)
            assertTrue(save.flush())
            assertEquals(listOf(SaveHealth.OK), health)
            assertTrue(restored(send, 2, after).accepted)
            val later = after + Input.Choose(7, 1)
            save.advance(later, 3)
            save.advance(later, 4)
            journal.close()
            open()
            val host = SessionStack(session, 4, { journal }) { error("redispatch") }
            assertFalse(operation.reconcile(host))
            assertNull(storage.reserve(2, send))
            assertNull(read())
            assertNull(journal.board.find())
            assertTrue(save.flush())
            assertEquals(2, health.size)
            assertTrue(restored(send, 4, later).accepted)
            assertTrue(operation.reconcile(host))
            assertFalse(operation.reconcile(writer))
            assertNull(journal.board.prepare())
            assertEquals(atPress, reads)
            assertEquals(1, actor.calls.size)
        } finally {
            save.close()
        }
    }

    @Test fun unchangedRefusalOnAnExistingSlotWritesExactlyOnceAndWaitsForTheNewHost() = runBlocking {
        val storage = StackSlot(slot) { checkpoint(it)?.second }
        durable = storage
        install(payload(prior, 8))
        add(false)
        val send = dispatch(file)
        val atPress = reads
        val io = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val health = mutableListOf<SaveHealth>()
        val save = CheckpointActor(this, io, frame, operation, 2, Files.readAllBytes(slot)) { health.add(it) }
        try {
            save.checkpoint()
            assertTrue(save.flush())
            assertTrue(health.isEmpty())
            assertTrue(operation.record(2, send.input, false, prior, prior, save::checkpoint))
            actor.calls.single().completed(false, null)
            assertNull(StackSave.read(send, slot) { checkpoint(it)?.second })
            assertFalse(operation.reconcile(writer))
            assertNull(storage.reserve(2, send))
            journal.close()
            open()
            assertNull(read())
            assertNull(journal.board.find())
            assertTrue(save.flush())
            assertFalse(restored(send, 8, prior).accepted)
            save.checkpoint()
            assertTrue(save.flush())
            assertEquals(listOf(SaveHealth.OK), health)
            assertFalse(writer.acknowledge(send))
            assertNull(storage.reserve(2, send))
            val host = SessionStack(session, 4, { journal }) { error("redispatch") }
            assertTrue(operation.reconcile(host))
            assertFalse(operation.reconcile(writer))
            assertEquals(listOf("file:a"), journal.board.chips)
            assertNull(journal.board.find())
            assertEquals(atPress, reads)
            assertNotNull(read()!!.find!!())
            assertEquals(1, actor.calls.size)
        } finally {
            save.close()
        }
    }

    @Test fun interruptedCaptureRetriesOnlyTheCheckpointAndFailedAcknowledgementKeepsTheSlot() = runBlocking {
        val storage = StackSlot(slot) { checkpoint(it)?.second }
        durable = storage
        install(payload(prior, 5))
        val send = dispatch()
        val atPress = reads
        val io = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val save = CheckpointActor(this, io, frame, operation, 2, Files.readAllBytes(slot)) {}
        try {
            assertThrows(IllegalStateException::class.java) {
                operation.record(2, send.input, false, prior, prior) { error("interrupted before capture") }
            }
            assertFalse(operation.record(2, send.input, false, prior, prior) { error("duplicate") })
            assertFalse(operation.needsCheckpoint(3, prior))
            assertFalse(operation.needsCheckpoint(2, prior + chosen))
            assertTrue(operation.needsCheckpoint(2, prior))
            save.checkpoint()
            assertFalse(operation.needsCheckpoint(2, prior))
            assertTrue(save.flush())
            assertTrue(writer.receipt(restored(send, 5, prior)))
            val offline = Files.move(directory, directory.resolveSibling("offline"))
            try {
                assertThrows(NoSuchFileException::class.java) { operation.reconcile(writer) }
                assertNull(storage.reserve(2, send))
                assertNull(journal.board.find())
            } finally {
                Files.move(offline, directory)
            }
            journal.close()
            open()
            assertTrue(operation.reconcile(writer))
            assertNull(journal.board.find())
            assertEquals(atPress, reads)
            assertEquals(1, actor.calls.size)
        } finally {
            save.close()
        }
    }

    @Test fun refusalSurvivesForcedAutosaveRetryAndAConflatedLaterMatchingChoice() = runBlocking {
        val unavailable = directory.resolveSibling("offline")
        val storage = StackSlot(unavailable.resolve("current")) { checkpoint(it)?.second }
        durable = storage
        add(true)
        val send = dispatch(pin)
        val atPress = reads
        val io = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val health = mutableListOf<SaveHealth>()
        val save = CheckpointActor(this, io, frame, operation, 2) { health.add(it) }
        try {
            assertTrue(operation.record(2, send.input, false, prior, prior) { save.advance(prior, 1) })
            actor.calls.single().completed(false, null)
            assertFalse(save.flush())
            assertEquals(listOf(SaveHealth.FAILING, SaveHealth.FAILING), health)
            assertFalse(operation.reconcile(writer))
            assertNull(storage.reserve(3, send))
            Files.createDirectory(unavailable)
            journal.close()
            open()
            save.advance(prior + chosen, 3)
            assertTrue(save.flush())
            assertEquals(SaveHealth.OK, health.last())
            assertTrue(operation.reconcile(writer))
            assertEquals(listOf("pin:a"), journal.board.chips)
            assertNull(journal.board.find())
            assertEquals(atPress, reads)
            assertNotNull(read()!!.find!!())
            assertEquals(1, actor.calls.size)
        } finally {
            save.close()
        }
    }

    @Test fun replacementDuringWriteCannotRegressAnIdenticalJournalOrCrossAnAcknowledgement() {
        var hook: () -> Unit = {}
        val storage = StackSlot(slot) { bytes ->
            val callback = hook
            hook = {}
            callback()
            checkpoint(bytes)?.second
        }
        durable = storage
        val send = dispatch()
        val old = operation
        assertFalse(old.record(3, send.input, false, prior, prior) { error("wrong run") })
        assertFalse(old.record(2, send.input.copy(), false, prior, prior) { error("wrong input") })
        assertTrue(old.record(2, send.input, false, prior, prior) {})
        assertFalse(old.record(2, send.input, true, prior, prior + chosen) { error("duplicate") })
        fun capture(n: Int) = old.capture(2, false, prior) { payload(prior, n) }!!
        val first = capture(1)
        assertTrue(first.install())
        val slow = capture(2)
        hook = { assertTrue(capture(3).install()) }
        assertFalse(slow.install())
        assertFalse(restored(send, 3, prior).accepted)
        assertNull(old.capture(2, true, prior) { error("replacement") })
        assertNull(old.capture(3, false, prior) { error("wrong run") })
        assertNull(old.capture(2, false, emptyList()) { error("rewind") })
        lateinit var latest: StackSlot.Ticket
        hook = { latest = capture(4) }
        assertFalse(old.reconcile(writer))
        assertTrue(latest.install())
        assertFalse(restored(send, 4, prior).accepted)
        hook = { assertTrue(capture(5).install()) }
        assertFalse(old.reconcile(writer))
        assertFalse(restored(send, 5, prior).accepted)
        assertTrue(old.reconcile(writer))
        val next = dispatch()
        assertNotEquals(next.id, send.id)
        assertFalse(first.install())
        assertFalse(latest.install())
        assertFalse(old.reconcile(writer))
        assertNull(old.capture(2, false, prior) { error("retired") })
        assertEquals(next, writer.pending)
        assertEquals(2, actor.calls.size)
    }

    @Test fun incompleteOrDamagedCheckpointCannotDisplaceAValidImage() {
        durable = StackSlot(slot) { checkpoint(it)?.second }
        val send = dispatch()
        val after = prior + chosen
        assertTrue(operation.record(2, send.input, true, prior, after) {})
        fun issue(bytes: ByteArray) = operation.capture(2, false, after) { bytes }!!
        assertTrue(issue(payload(after, 1)).install())
        for (bad in listOf(payload(prior, 2), payload(after, 2).also { it[6] = it[6].inc() })) {
            assertFalse(issue(bad).install())
            assertFalse(operation.reconcile(writer))
            assertTrue(restored(send, 1, after).accepted)
        }
        assertTrue(issue(payload(after, 3)).install())
        assertTrue(operation.reconcile(writer))
        assertTrue(restored(send, 3, after).accepted)
    }
}
