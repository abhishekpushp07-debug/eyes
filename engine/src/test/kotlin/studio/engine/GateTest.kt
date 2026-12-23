package studio.engine

import studio.engine.director.Gate
import studio.engine.director.RevealLoop
import studio.engine.director.remainingMs
import studio.engine.world.World
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class GateTest {
    private val fixture = sample()
    private val title = fixture.first
    private val sender =
        title.cast.contacts
            .first { it.kind == ContactKind.PERSON }
            .id
    private val context =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val ops = listOf(Op.Enter(context), Op.Say(sender, Body.Text("Hello")), Op.Lock("End", true))
    private val pack = EpisodePack(fixture.second.header, ops)
    private val step = CheckedVm.run(pack, World.start(title, pack))
    private val gate = Gate(HOUR, "Scheduled")

    @Test
    fun waitingIsBasedOnTheDeadlineEvenAfterRestart() {
        val saved =
            loop(gate).use { time ->
                time.director.focus(context)
                time.director.onStep(step)
                time.advance(HOUR - ONE)
                assertEquals(NONE, time.director.state.value.revealed)
                assertEquals(ONE, gate.remainingMs(time.clock))
                time.director.state.value.gate
            }
        assertEquals(gate, saved)
        loop(saved).use { time ->
            time.setEpochMs(HOUR - ONE)
            time.director.focus(context)
            time.director.onStep(step)
            time.advance(ZERO)
            assertEquals(NONE, time.director.state.value.revealed)
            time.advance(ONE)
            assertNull(time.director.state.value.gate)
            time.advanceUntilIdle()
            assertEquals(step.world.seq, time.director.state.value.revealed)
            assertTrue(time.nowMs < HOUR)
        }
    }

    @Test
    fun theGateIsOffByDefaultAndDebugCanClearIt() {
        loop(null).use { assertNull(it.director.state.value.gate) }
        loop(gate).use { time ->
            time.director.focus(context)
            time.director.onStep(step)
            time.advance(ZERO)
            time.director.clearGate()
            time.advanceUntilIdle()
            assertEquals(step.world.seq, time.director.state.value.revealed)
            assertTrue(time.nowMs < HOUR)
        }
    }

    private fun loop(gate: Gate?) =
        VirtualDirector(
            { s, c -> RevealLoop(s, title, pack, c, locked = false, gate = gate) },
            { it.state },
        )

    private companion object {
        const val HOUR = 3_600_000L
        const val NONE = 0
        const val ONE = 1L
        const val ZERO = 0L
    }
}
