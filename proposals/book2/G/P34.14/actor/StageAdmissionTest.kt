package studio.engine.session

import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.*
import studio.engine.vm.*
import studio.kernel.WallClock
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.ir.*
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack

class StageAdmissionTest {
    private val first = episode(listOf(Op.Hold(1))).interactions.single()
    private val second = episode(emptyList()).interactions.single()
    private val pack = PackCodec.V1.run {
        decode(encode(EpisodePack(header, listOf(Op.Ask(0), Op.Ask(1), Op.Lock("", true)),
            listOf(first, second)))).getOrNull()!!
    }
    private val manifest = TitleManifest(header.title, "test", 1, 1, seasons = emptyList(),
        attention = studio.script.model.AttentionMode.FREE)
    private val title = TitlePack.decode(TitlePack(manifest, start.cast, emptyMap(), CatalogEntry.from(manifest),
        emptyMap(), emptyMap(), false).encode()).getOrNull()!!
    private var now = 0L
    private val clock = object : WallClock {
        override fun monotonicMs() = now
        override fun epochMs() = now
    }
    private val delays = mapOf(OutcomePoint(0, 0, 0, 1) to 125L)
    private val next = Input.Choose(1, 0)
    private fun CoroutineScope.loop(saved: DirectorSnapshot? = null, gate: Gate? = null) =
        RevealLoop(this, title, pack, clock, Sleeper { awaitCancellation() }, locked = false,
            restored = saved, gate = gate)

    private data class Row(val journal: Journal, val world: studio.engine.world.World)

    private inner class Writer(val loop: RevealLoop) {
        val row = java.util.concurrent.atomic.AtomicReference(Row(Journal(), Vm.run(pack, start).world))
        val journal get() = row.get().journal
        val world get() = row.get().world

        suspend fun apply(input: Input): Boolean {
            val before = row.get()
            val step = Vm.applyRecorded(pack, before.world, input).getOrNull() ?: return false
            if (step.world.fault != null || step.world === before.world) return false
            val candidate = Row(before.journal.append(input, before.world, step), step.world)
            if (input.bookmarkSeq != null) return row.compareAndSet(before, candidate)
            return loop.stagedStep(step, OutcomeStage(candidate.journal, delays)) {
                row.compareAndSet(before, candidate)
            }
        }
    }

    private val stage = OutcomeStage(Journal().append(Input.Choose(0, 0)), delays)

    @Test fun refusalAndCancellationBeforeDispatchLeaveNoPresentation() = runBlocking {
        loop().use { loop ->
            val before = loop.snapshot()
            val request = launch(start = CoroutineStart.UNDISPATCHED) {
                loop.stagedStep(choose(pack), stage) { error("cancelled request reached commit") }
            }
            request.cancelAndJoin()
            assertFalse(loop.stagedStep(choose(pack), stage) { false })
            loop.setPace(Pace.INSTANT)
            loop.sync()
            assertNull(loop.opening)
            assertEquals(before.completedEmits, loop.snapshot().completedEmits)
        }
    }

    @Test fun closeAtCommitKeepsTheReplayRowEvenWithoutSync() = runBlocking {
        val original = loop()
        val step = choose(pack)
        var committed: Step? = null
        assertTrue(original.stagedStep(step, stage) {
            committed = step
            original.close()
            true
        })
        assertTrue(runCatching { original.sync() }.isFailure)
        loop().use { replacement ->
            replacement.setPace(Pace.INSTANT)
            assertTrue(replacement.beginStagedStep(checkNotNull(committed), stage, false, null))
            replacement.sync()
            assertNotNull(replacement.opening)
            assertFalse(replacement.beginStagedStep(step, stage, false, null))
        }
    }

    @Test fun teardownDuringCheckpointReplaysOnlyThePublishedInput() = runBlocking {
        val file = java.io.File.createTempFile("journal", ".json")
        try {
            loop().use { live ->
                val writer = Writer(live)
                assertTrue(writer.apply(Input.Choose(0, 0)))
                val captured = live.checkpoint { _, _, _ ->
                    val row = writer.row.get()
                    live.close()
                    row.journal
                }
                // Flush the journal outside the lock, without a final sync.
                file.outputStream().use { stream ->
                    stream.write(Json.encodeToString(Journal.serializer(), captured).encodeToByteArray())
                    stream.fd.sync()
                }
            }
            val saved = Json.decodeFromString(Journal.serializer(), file.readText())
            val replay = Vm.applyRecorded(pack, Vm.run(pack, start).world, saved.inputs.single()).getOrNull()!!
            loop().use { fresh ->
                fresh.setPace(Pace.INSTANT)
                assertTrue(fresh.beginStagedStep(replay, OutcomeStage(saved, delays), false, null))
                fresh.sync()
                val token = checkNotNull(fresh.opening)
                assertEquals(2, fresh.snapshot().completedEmits)
                fresh.stageDark(token)
                fresh.sync()
                now = 125
                fresh.stageWake(token)
                fresh.sync()
                assertNull(fresh.opening)
                assertEquals(replay.emits.size, fresh.snapshot().completedEmits)
            }
        } finally {
            file.delete()
        }
    }

    @Test fun ordinaryAndStagedWritersCannotReplaceEachOther() = runBlocking {
        val step = choose(pack)
        loop().use { loop ->
            loop.onStep(step)
            assertFalse(loop.stagedStep(step, stage) { error("mixed mode") })
        }
        loop().use { loop ->
            assertTrue(loop.stagedStep(step, stage) { true })
            loop.onStep(step)
            loop.beginStep(step, true, 8)
            loop.setPace(Pace.INSTANT)
            loop.sync()
            val token = checkNotNull(loop.opening)
            loop.stageDark(token)
            loop.sync()
            now = 125
            loop.stageWake(token)
            loop.sync()
            assertNull(loop.opening)
            assertFalse(loop.state.value.locked)
        }
    }

    @Test fun secondChoiceDuringHoldCannotReplaceAnUpcomingLock() = runBlocking {
        loop().use { loop ->
            val writer = Writer(loop)
            assertTrue(writer.apply(Input.Choose(0, 0)))
            loop.sync()
            assertEquals(DirectorMode.HOLDING, loop.state.value.mode)
            assertTrue(loop.state.value.accepts(next, writer.world))
            assertNull(loop.opening)
            val before = writer.world
            val source = writer.journal
            assertNotNull(Vm.applyRecorded(pack, before, next).getOrNull())
            assertFalse(writer.apply(next))
            assertSame(before, writer.world)
            assertSame(source, writer.journal)
            loop.setPace(Pace.INSTANT)
            loop.sync()
            val token = checkNotNull(loop.opening)
            loop.stageDark(token)
            loop.pause()
            loop.sync()
            now = 125
            loop.stageWake(token)
            assertFalse(writer.apply(next))
            loop.resume()
            loop.sync()
            assertSame(token, loop.opening)
            assertFalse(writer.apply(next))
            assertSame(source, writer.journal)
            loop.stageWake(token)
            assertTrue(writer.apply(next))
            loop.sync()
            assertEquals(2, writer.journal.inputs.size)
            assertEquals(DirectorMode.ENDED, loop.state.value.mode)
        }
    }

    @Test fun closedLoopDoesNotCommitAChoice() = runBlocking {
        val old = loop()
        val writer = Writer(old)
        val before = writer.world
        old.close()
        assertFalse(writer.apply(Input.Choose(0, 0)))
        assertSame(before, writer.world)
        assertTrue(writer.journal.inputs.isEmpty())
    }

    @Test fun restoredStageRespectsGateRecapAndDraft() = runBlocking {
        val step = choose(pack)
        val saved = DirectorSnapshot(locked = false, pace = Pace.INSTANT, gate = Gate(20, "wait"))
        val journal = Journal().append(Input.Choose(0, 0))
        loop(saved).use { loop ->
            assertTrue(loop.beginStagedStep(step, OutcomeStage(journal, delays), true, 7))
            loop.sync()
            assertNotNull(loop.state.value.gate)
            assertNull(loop.opening)
            loop.clearGate()
            loop.sync()
            assertNull(loop.opening)
            assertEquals(7, loop.checkpoint { _, _, draft -> draft })
            loop.dismissRecap()
            loop.sync()
            assertNotNull(loop.opening)
            assertEquals(2, loop.snapshot().completedEmits)
        }
    }

    private val line = Op.Say(me, Body.Text("x"))
    private fun decoded(value: EpisodePack) = PackCodec.V1.run { decode(encode(value)).getOrNull()!! }
    private val sendPack = decoded(EpisodePack(header, listOf(line, Op.Lock("", true)), emptyList()))
    private val instant = DirectorSnapshot(locked = false, pace = Pace.INSTANT, focus = start.context)

    private fun retry(auto: Boolean) = runBlocking {
        val boot = Vm.run(sendPack, start)
        lateinit var writer: StageSender
        val posts = mutableListOf<StageSender.Request>()
        val file = java.io.File.createTempFile("retry", ".json")
        try {
            RevealLoop(this, title, sendPack, clock, Sleeper { awaitCancellation() }, restored = instant,
                autoSend = auto, send = { writer.reserve(writer.row)?.let(posts::add) }).use { loop ->
                writer = StageSender(loop, sendPack, Journal(), boot.world)
                val original = writer.row
                loop.retainStagedSend()
                assertTrue(loop.beginStagedStep(boot, OutcomeStage(original.journal, emptyMap()), false, null))
                loop.sync()
                assertEquals(if (auto) 1 else 0, posts.size)
                repeat(2) { loop.tapSend() }
                loop.sync()
                val refused = posts.single()
                val ready = loop.state.value
                assertNotNull(ready.ready)
                loop.pause()
                loop.sync()
                val frozen = loop.state.value
                assertFalse(writer.submit(refused))
                loop.sync()
                assertEquals(frozen, loop.state.value)
                loop.resume()
                loop.sync()
                assertEquals(ready.ready, loop.state.value.ready)
                assertEquals(1, posts.size)
                assertSame(original, writer.row)
                assertSame(boot.world, writer.row.world)
                assertTrue(writer.row.journal.inputs.isEmpty())
                assertEquals(0L, file.length())
                repeat(2) { loop.tapSend() }
                loop.sync()
                assertEquals(2, posts.size)
                repeat(2) { assertFalse(writer.submit(refused)) }
                assertTrue(writer.submit(posts.last()))
                loop.sync()
                val committed = writer.row
                assertNotSame(original.world, committed.world)
                assertNull(loop.state.value.ready)
                assertEquals(DirectorMode.ENDED, loop.state.value.mode)
                file.writeText(Json.encodeToString(Journal.serializer(), committed.journal))
                repeat(2) { assertFalse(writer.submit(posts.last())) }
                assertSame(committed, writer.row)
                assertNull(writer.reserve(original))
                assertEquals(listOf(Input.Send), Json.decodeFromString(Journal.serializer(), file.readText()).inputs)
            }
        } finally {
            file.delete()
        }
    }

    @Test fun autoAndTwoTapsSurviveRefusal() = retry(true)
    @Test fun twoManualTapsSurviveRefusal() = retry(false)

    @Test fun darkRefusalRequiresAFreshTapAfterWake() = runBlocking {
        val staged = decoded(episode(listOf(Op.Hold(1)), line, Op.Lock("", true)))
        val step = choose(staged)
        val posts = mutableListOf<StageSender.Request>()
        lateinit var writer: StageSender
        RevealLoop(this, title, staged, clock, Sleeper { awaitCancellation() }, restored = instant,
            send = { writer.reserve(writer.row)?.let(posts::add) }).use { loop ->
            writer = StageSender(loop, staged, Journal().append(Input.Choose(0, 0)), step.world, delays)
            val before = writer.row
            loop.retainStagedSend()
            assertTrue(loop.beginStagedStep(step, OutcomeStage(before.journal, delays), false, null))
            loop.sync()
            val token = checkNotNull(loop.opening)
            loop.stageDark(token)
            loop.sync()
            // Inject an early request even though the screen has not yet offered a line.
            val early = checkNotNull(writer.reserve(before))
            assertFalse(writer.submit(early))
            assertSame(before, writer.row)
            assertNull(loop.state.value.ready)
            now = 125
            loop.stageWake(token)
            loop.sync()
            loop.focus(start.context)
            loop.sync()
            assertTrue(posts.isEmpty())
            assertFalse(writer.submit(early))
            loop.tapSend()
            loop.sync()
            assertTrue(writer.submit(posts.single()))
            assertEquals(listOf(Input.Choose(0, 0), Input.Send), writer.row.journal.inputs)
        }
    }

    @Test fun cancelledReplyRecoversPublishedRevisionWithoutReplay() = runBlocking {
        val held = ArrayDeque<Runnable>()
        val dispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) { held.add(block) }
        }
        val boot = Vm.run(sendPack, start)
        lateinit var writer: StageSender
        lateinit var request: StageSender.Request
        RevealLoop(this, title, sendPack, clock, Sleeper { awaitCancellation() }, restored = instant,
            send = { request = checkNotNull(writer.reserve(writer.row)) }).use { loop ->
            writer = StageSender(loop, sendPack, Journal(), boot.world)
            val before = writer.row
            loop.retainStagedSend()
            assertTrue(loop.beginStagedStep(boot, OutcomeStage(before.journal, emptyMap()), false, null))
            loop.tapSend()
            loop.sync()
            val caller = launch(dispatcher, start = CoroutineStart.UNDISPATCHED) {
                writer.submit(request)
                fail("reply should be lost")
            }
            loop.sync()
            val committed = writer.row
            assertEquals(listOf(Input.Send), committed.journal.inputs)
            caller.cancel()
            held.removeFirst().run()
            caller.join()
            assertTrue(caller.isCancelled)
            assertNull(writer.reserve(before))
            assertFalse(writer.submit(request))
            assertSame(committed, writer.retire())
            assertNull(writer.reserve(committed))
            RevealLoop(this, title, sendPack, clock, Sleeper { awaitCancellation() }).use { fresh ->
                val replacement = StageSender(fresh, sendPack, committed.journal, committed.world)
                assertFalse(replacement.submit(request))
                assertEquals(1, replacement.row.journal.inputs.size)
            }
        }
    }

    private fun refocus(auto: Boolean, refuse: Boolean, paused: Boolean = false) = runBlocking {
        val repeated = decoded(EpisodePack(header, listOf(line, line, Op.Lock("", true)), emptyList()))
        val boot = Vm.run(repeated, start)
        lateinit var writer: StageSender
        val posts = mutableListOf<StageSender.Request>()
        var signals = 0
        RevealLoop(this, title, repeated, clock, Sleeper { awaitCancellation() }, restored = instant,
            autoSend = auto, send = {
                signals++
                writer.reserve(writer.row)?.let(posts::add)
            }).use { loop ->
            writer = StageSender(loop, repeated, Journal(), boot.world)
            val before = writer.row
            loop.retainStagedSend()
            assertTrue(loop.beginStagedStep(boot, OutcomeStage(before.journal, emptyMap()), false, null))
            if (!auto) loop.tapSend()
            loop.sync()
            val stale = posts.single()
            if (refuse) {
                loop.pause()
                assertFalse(writer.submit(stale))
                loop.resume()
                loop.sync()
            }
            if (paused) loop.pause()
            loop.focus(null)
            loop.sync()
            if (!paused) assertNull(loop.state.value.ready)
            loop.focus(start.context)
            if (paused) loop.resume()
            loop.sync()
            assertSame(before, writer.row)
            assertEquals("refocus must not send without a tap", 1, signals)
            assertEquals(1, posts.size)
            assertNotNull(loop.state.value.ready)
            if (!refuse && !auto) assertFalse(writer.submit(stale))
            repeat(2) { loop.tapSend() }
            loop.sync()
            assertEquals(2, posts.size)
            assertFalse(writer.submit(stale))
            assertTrue(writer.submit(posts[1]))
            loop.sync()
            assertEquals(listOf(Input.Send), writer.row.journal.inputs)
            assertEquals(if (auto) 3 else 2, posts.size)
            if (!auto) loop.tapSend()
            loop.sync()
            assertTrue(writer.submit(posts[2]))
            loop.sync()
            assertEquals(listOf(Input.Send, Input.Send), writer.row.journal.inputs)
            assertEquals(DirectorMode.ENDED, loop.state.value.mode)
        }
    }

    @Test fun refusedAutoWaitsForTapOnRefocus() = refocus(auto = true, refuse = true)
    @Test fun refusedManualWaitsForTapOnRefocus() = refocus(auto = false, refuse = true)
    @Test fun oldManualRequestCannotCommitAfterRoundTrip() = refocus(auto = false, refuse = false)
    @Test fun pausedRoundTripInvalidatesReservation() = refocus(auto = false, refuse = false, paused = true)
    @Test fun freshTapSupersedesAnOldAutoReservation() = refocus(auto = true, refuse = false)

    @Test fun retirementWinsBeforeQueuedPublication() = runBlocking<Unit> {
        val boot = Vm.run(sendPack, start)
        lateinit var sender: StageSender
        lateinit var request: StageSender.Request
        RevealLoop(this, title, sendPack, clock, Sleeper { awaitCancellation() }, restored = instant,
            autoSend = true, send = { request = checkNotNull(sender.reserve(sender.row)) }).use { loop ->
            sender = StageSender(loop, sendPack, Journal(), boot.world)
            val original = sender.row
            loop.retainStagedSend()
            assertTrue(loop.beginStagedStep(boot, OutcomeStage(original.journal, emptyMap()), false, null))
            loop.sync()
            val posted = async(start = CoroutineStart.UNDISPATCHED) { sender.submit(request) }
            val saved = sender.handoff()
            assertFalse(posted.await())
            loop.sync()
            assertSame(original, saved.row)
            assertSame(original, sender.row)
            assertEquals(0, saved.screen.manualSendAt)
            assertEquals(0, loop.state.value.revealed)
            assertNull(sender.reserve(original))
            assertThrows(IllegalStateException::class.java) { sender.handoff() }
        }
    }

    @Test fun restoredAttemptRejectsOtherPositionAndDoesNotPoisonNextLine() = runBlocking {
        val pack = decoded(EpisodePack(header, listOf(line, line, Op.Lock("", true)), emptyList()))
        val boot = Vm.run(pack, start)
        val posts = mutableListOf<StageSender.Request>()
        lateinit var sender: StageSender
        val saved = RevealLoop(this, title, pack, clock, Sleeper { awaitCancellation() }, restored = instant,
            autoSend = true, send = { sender.reserve(sender.row)?.let(posts::add) }).use { loop ->
            sender = StageSender(loop, pack, Journal(), boot.world)
            loop.retainStagedSend()
            assertTrue(loop.beginStagedStep(boot, OutcomeStage(sender.row.journal, emptyMap()), false, null))
            loop.sync()
            loop.pause()
            loop.sync()
            assertFalse(sender.submit(posts.single()))
            sender.handoff()
        }
        val screen = Json.decodeFromString(DirectorSnapshot.serializer(),
            Json.encodeToString(DirectorSnapshot.serializer(), saved.screen))
        RevealLoop(this, title, pack, clock, Sleeper { awaitCancellation() }, restored = screen,
            autoSend = true, send = { sender.reserve(sender.row)?.let(posts::add) }).use { loop ->
            sender = StageSender(loop, pack, saved.row.journal, saved.row.world)
            loop.retainStagedSend()
            loop.onStep(boot)
            loop.sync()
            assertFalse(loop.beginStagedStep(boot, OutcomeStage(Journal().append(Input.Send), emptyMap()), false, null))
            assertTrue(loop.beginStagedStep(boot, OutcomeStage(saved.row.journal, emptyMap()), false, null))
            loop.sync()
            assertNotNull(loop.state.value.ready)
            assertFalse(sender.submit(posts.single()))
            loop.tapSend()
            loop.sync()
            assertEquals(2, posts.size)
            assertTrue(sender.submit(posts.last()))
            loop.sync()
            assertEquals(3, posts.size)
            val next = sender.handoff()
            assertEquals(listOf(Input.Send), next.row.journal.inputs)
            assertEquals(1, next.screen.manualSendAt)
            assertFalse(sender.submit(posts.last()))
        }
    }
}
