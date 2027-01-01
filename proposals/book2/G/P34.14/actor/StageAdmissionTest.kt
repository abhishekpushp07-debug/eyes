package studio.engine.session

import kotlinx.coroutines.*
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

    // Single session writer. Hold both immutable candidates until the loop acknowledges admission.
    private inner class Writer(val loop: RevealLoop) {
        var journal = Journal()
        var world = Vm.run(pack, start).world

        suspend fun apply(input: Input): Boolean {
            val before = world
            val step = Vm.applyRecorded(pack, before, input).getOrNull() ?: return false
            if (step.world.fault != null || step.world === before) return false
            val candidate = journal.append(input, before, step)
            if (input.bookmarkSeq == null && !loop.stagedStep(step, OutcomeStage(candidate, delays))) return false
            journal = candidate
            world = step.world
            return true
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
}
