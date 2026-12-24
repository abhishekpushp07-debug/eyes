package studio.engine

import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SaveHealthTest {
    private val title = sample().first
    private val option = OptionDef("Match", targets = listOf(Target.Text("expected")))
    private val tool = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Pick", null, listOf(option))
    private val pack =
        EpisodePack(sample().second.header, listOf(Op.Ask(INDEX), Op.Lock("End", true)), listOf(tool)).withHashes()

    @Test
    fun fiveWriteFailuresDoNotInterruptPlayAndTheFirstRecoveryIncludesEveryInput() {
        val disk = MemoryFileSpace()
        val fault = FaultyFileSpace(failWrite = { it <= FAILURES })
        val slot = AtomicStore(faultyFiles(disk, fault))
        SaveRig(slot, source = SamplePacks { _, _ -> title to pack }).use { rig ->
            val session = rig.open()
            val health = assertIs<SaveHealth.FAILING>(session.state.value.saveHealth)
            assertEquals(NOW, health.since)
            assertFalse(health.showWarning(WARNING.dec()))
            assertTrue(health.showWarning(WARNING))
            session.intent(Intent.Unlock())
            repeat(INPUTS) { session.intent(Intent.Play(Input.Submit(INDEX, Target.Text("miss-$it")))) }
            rig.time.advance(NOW)
            assertNull(session.state.value.lastRejection)
            assertEquals(INPUTS, session.journal.inputs.size)
            assertEquals(INDEX, session.state.value.committedInputs)
            deadlines.forEachIndexed { index, deadline ->
                rig.time.advance(deadline - rig.time.nowMs - TICK)
                assertEquals(index.inc(), fault.writes)
                assertEquals(health, session.state.value.saveHealth)
                rig.time.advance(TICK)
            }
            assertEquals(FAILURES.inc(), fault.writes)
            assertEquals(SaveHealth.OK, session.state.value.saveHealth)
            assertEquals(INPUTS, session.state.value.committedInputs)
            val current = assertNotNull(AtomicStore(disk).load().getOrNull()?.current)
            assertEquals(INPUTS, current.journal.inputs.size)
            val hash = WorldHash.of(session.world)
            rig.close(session)
            val restored = rig.open()
            assertEquals(hash, WorldHash.of(restored.world))
            rig.close(restored)
        }
    }

    private companion object {
        const val INDEX = 0
        const val NOW = 0L
        const val TICK = 1L
        const val INPUTS = 3
        const val FAILURES = 5
        const val WARNING = 30_000L
        const val FIRST_RETRY = 1_000L
        const val SECOND_RETRY = 6_000L
        const val THIRD_RETRY = 36_000L
        const val FOURTH_RETRY = 96_000L
        const val FIFTH_RETRY = 156_000L
        val deadlines = listOf(FIRST_RETRY, SECOND_RETRY, THIRD_RETRY, FOURTH_RETRY, FIFTH_RETRY)
    }
}
