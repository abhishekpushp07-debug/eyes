package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorSnapshot
import studio.engine.director.RevealLoop
import studio.engine.vm.Input
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PlaybackProgressTest {
    private val fixture = sample()
    private val title = fixture.first
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val message = Op.Sys(SysEvent("ledger.open"))
    private val question =
        InteractionDef(Presentation.TOOL, "clock", Resolution.COMMIT, "Pick", null, listOf(OptionDef("Ok")))

    @Test
    fun completedSilenceAndLockNeverPlayAgainAfterAReopen() {
        val ops = listOf(Op.Enter(chat), message, Op.Hold(MINUTES), Op.Lock("Break", false), message, Op.Ask(ZERO))
        val pack = EpisodePack(fixture.second.header, ops, listOf(question))
        val point =
            load(pack).use { time ->
                time.advanceUntilIdle()
                assertTrue(time.timeline().any { it.state.silence != null })
                assertEquals("Break", time.director.state.value.lockText)
                time.director.unlock()
                time.director.focus(chat)
                time.advanceUntilIdle()
                assertEquals(ITEMS, time.director.state.value.revealed)
                time.director.snapshot()
            }
        load(pack, point).use { time ->
            time.advanceUntilIdle()
            assertFalse(time.timeline().any { it.state.locked || it.state.silence != null })
            assertEquals(ITEMS, time.director.state.value.revealed)
        }
    }

    @Test
    fun eachInputStartsWithItsOwnFullUnskippableHold() {
        val ops = listOf(Op.Enter(chat), message, Op.Ask(ZERO), message, Op.Lock("End", true))
        val hold = buildJsonObject { put("hold", SECONDS) }
        val stages = mapOf("stage.1" to hold, "stage.3" to hold)
        val pack = EpisodePack(fixture.second.header, ops, listOf(question), direction = stages)
        val pending = CheckedVm.run(pack, World.start(title, pack))
        load(pack).use { time ->
            time.advanceUntilIdle()
            val before = time.director.state.value.revealed
            val answer = validStep(pack, pending.world, Input.Choose(ZERO, ZERO))
            time.director.onStep(answer)
            time.observe(time.director.state) { state ->
                if (state.mode == studio.engine.director.DirectorMode.HOLDING) time.director.hurry()
            }
            time.advanceUntilIdle()
            val first = time.timeline().first { it.state.revealed == before.inc() }.atMs
            val second = time.timeline().first { it.state.revealed == before + ITEMS }.atMs
            assertTrue(second - first >= HOLD_MS)
        }
    }

    private fun load(
        pack: EpisodePack,
        point: DirectorSnapshot? = null,
    ) = VirtualDirector(
        { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false, restored = point) },
        { it.state },
    ).also {
        it.director.focus(chat)
        it.director.onStep(CheckedVm.run(pack, World.start(title, pack)))
    }

    private companion object {
        const val ZERO = 0
        const val MINUTES = 3
        const val ITEMS = 2
        const val SECONDS = 12
        const val HOLD_MS = 12_000L
    }
}
