package studio.engine

import kotlinx.coroutines.launch
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.FaultyFileSpace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Cancel the parent job directly. Neither Intent.Close nor a manual flush can rescue a pending input. */
internal class InputDurabilityTest {
    private val fixture = sample()
    private val option = OptionDef("Match", targets = listOf(Target.Text("expected")))
    private val tool = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Pick", null, listOf(option))
    private val pack =
        EpisodePack(fixture.second.header, listOf(Op.Ask(INDEX), Op.Lock("End", true)), listOf(tool)).withHashes()
    private val source = SamplePacks { _, _ -> fixture.first to pack }
    private val disk = MemoryFileSpace()
    private val store = AtomicStore(disk)

    @Test
    fun killingTheActorBeforeItsNextWriteDoesNotRollBackAVisibleChoice() {
        val seen = mutableListOf<Int>()
        val before =
            SaveRig(store, source = source).use { rig ->
                val session = rig.unlock()
                val original = WorldHash.of(session.world)
                rig.time.observe(session.state) { seen.add(it.view.raw.stats.inputs) }
                session.attempt(INDEX)
                rig.time.advance(WRITE_INTERVAL.dec())
                assertEquals(ONE, session.journal.inputs.size)
                assertEquals(INDEX, saved())
                assertEquals(original, WorldHash.of(session.state.value.view.raw))
                original
            }
        assertTrue(seen.isNotEmpty() && seen.all { it == INDEX })
        assertRestored(before, INDEX)
    }

    @Test
    fun aBurstPublishesOnlyDurablePrefixesAndReopensWithoutAFlush() {
        val faults = FaultyFileSpace()
        val observed = mutableListOf<Pair<Int, Int>>()
        val hash =
            SaveRig(AtomicStore(faultyFiles(disk, faults)), source = source).use { rig ->
                val session = rig.unlock()
                rig.time.observe(session.state) { state ->
                    if (state.status == SessionStatus.PLAYING) {
                        observed.add(state.view.raw.stats.inputs to saved())
                    }
                }
                repeat(INPUTS) { index ->
                    session.attempt(index)
                    rig.time.advance(INTERVAL)
                }
                assertEquals(INPUTS, session.journal.inputs.size)
                assertEquals(INPUTS, session.state.value.committedInputs)
                assertEquals(INPUTS, session.state.value.view.raw.stats.inputs)
                assertTrue(faults.writes <= MAX_WRITES)
                WorldHash.of(session.state.value.view.raw)
            }
        assertTrue(observed.any { it.first in ONE until INPUTS })
        assertTrue(observed.all { (shown, written) -> shown <= written })
        assertRestored(hash, INPUTS)
    }

    @Test
    fun anEmptyRestartIsPublishedOnlyAfterThePreviousJournalIsReplaced() {
        val observed = mutableListOf<Pair<Int, Int>>()
        SaveRig(store, source = source).use { rig ->
            val session = rig.unlock()
            session.attempt(INDEX)
            rig.time.advance(WRITE_INTERVAL)
            assertEquals(ONE, saved())
            rig.time.observe(session.state) { state ->
                if (state.status == SessionStatus.PLAYING) {
                    observed.add(state.committedInputs to saved())
                }
            }
            session.intent(Intent.View(ViewState(route = "title")))
            session.intent(Intent.RestartEpisode)
            rig.time.advance(NOW)
            assertEquals(INDEX, session.state.value.committedInputs)
            assertEquals(INDEX, saved())
            assertTrue(observed.contains(ONE to ONE) && observed.contains(INDEX to INDEX))
            assertTrue(observed.all { (shown, written) -> shown == written })
        }
    }

    @Test
    fun aSuccessfulFlushRetryCannotReleaseAYoungerUnwrittenInput() {
        val fault = FaultyFileSpace(failWrite = { it == FIRST_INPUT_WRITE })
        SaveRig(AtomicStore(faultyFiles(disk, fault)), source = source).use { rig ->
            val session = rig.unlock()
            session.attempt(INDEX)
            rig.time.advance(NOW)
            var flushed = false
            rig.time.scope.launch { flushed = session.flush() }
            rig.time.scope.launch { session.attempt(ONE) }
            rig.time.advance(NOW)
            assertTrue(flushed)
            assertEquals(TWO, session.journal.inputs.size)
            assertEquals(ONE, saved())
            assertEquals(ONE, session.state.value.view.raw.stats.inputs)
            assertEquals(SaveHealth.OK, session.state.value.saveHealth)
            rig.time.advance(WRITE_INTERVAL)
            assertEquals(TWO, session.state.value.committedInputs)
            assertEquals(TWO, saved())
        }
    }

    @Test
    fun aFailedDiskExplicitlyEntersMemoryOnlyPlayUntilTheFullPrefixIsSaved() {
        val fault = FaultyFileSpace(failWrite = { it == FIRST_INPUT_WRITE })
        val hash =
            SaveRig(AtomicStore(faultyFiles(disk, fault)), source = source).use { rig ->
                val session = rig.unlock()
                session.attempt(INDEX)
                rig.time.advance(WRITE_INTERVAL)
                assertIs<SaveHealth.FAILING>(session.state.value.saveHealth)
                assertEquals(ONE, session.state.value.view.raw.stats.inputs)
                assertEquals(INDEX, session.state.value.committedInputs)
                assertEquals(INDEX, saved())
                session.attempt(ONE)
                rig.time.advance(RETRY)
                assertEquals(SaveHealth.OK, session.state.value.saveHealth)
                assertEquals(TWO, session.state.value.committedInputs)
                assertEquals(TWO, saved())
                WorldHash.of(session.state.value.view.raw)
            }
        assertRestored(hash, TWO)
    }

    private fun SaveRig.unlock(): TitleSession =
        open().also {
            it.intent(Intent.Unlock())
            time.advance(NOW)
        }

    private fun TitleSession.attempt(index: Int) {
        intent(Intent.Play(Input.Submit(INDEX, Target.Text("miss-$index"))))
    }

    private fun saved(): Int = assertNotNull(store.load().getOrNull()?.current).journal.inputs.size

    private fun assertRestored(
        hash: String,
        count: Int,
    ) {
        SaveRig(store, source = source).use { rig ->
            val session = rig.open()
            assertEquals(hash, WorldHash.of(session.state.value.view.raw))
            assertEquals(count, session.state.value.committedInputs)
            assertEquals(count, session.journal.inputs.size)
        }
    }

    private companion object {
        const val INDEX = 0
        const val ONE = 1
        const val TWO = 2
        const val FIRST_INPUT_WRITE = 2
        const val NOW = 0L
        const val INTERVAL = 20L
        const val INPUTS = 50
        const val MAX_WRITES = 3
        const val WRITE_INTERVAL = 500L
        const val RETRY = 1_000L
    }
}
