package studio.engine

import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.ClockSleeper
import studio.engine.director.Cue
import studio.engine.director.CueBus
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.director.RevealLoop
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.TimedState
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class BackpressureTest {
    @Test
    fun conflatedUiCannotDelayRevealsOrLoseTheLastState() {
        val instant = observe(ZERO)
        val slow = observe(UI_COST)
        assertEquals(instant, slow)
        assertEquals(DirectorMode.ENDED, slow.last().state.mode)
        assertEquals(MESSAGES, slow.last().state.revealed)
    }

    @Test
    fun cueOverflowKeepsTheNewestSignalsWithoutBlocking() {
        val bus = CueBus()
        val chat = OpContext.InThread(ThreadId("nell"))
        val signals = List(BURST) { Cue(it.toString(), chat) }
        val received = mutableListOf<Cue>()
        VirtualDirector({ _, _ -> MutableStateFlow(false) }, { it }).use { v ->
            val sleeper = ClockSleeper(v.clock)
            v.observe(bus.events) {
                sleeper.sleep(UI_COST)
                received.add(it)
            }
            signals.forEach { bus.publish(it, paused = false) }
            assertEquals(ZERO, v.nowMs)
            v.advanceUntilIdle()
            assertEquals(listOf(signals.first()) + signals.takeLast(CAPACITY), received)
        }
    }

    private fun observe(cost: Long): List<TimedState<DirectorState>> {
        val (title, base) = sample()
        val chat = OpContext.InThread(ThreadId("nell"))
        val bubble = Op.Say(ContactId("nell"), Body.Text("OK"))
        val ops = listOf(Op.Enter(chat)) + List(MESSAGES) { bubble } + Op.Lock("End", true)
        val pack = EpisodePack(base.header, ops)
        val start = CheckedVm.run(pack, World.start(title, pack))
        val virtual =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) },
                { it.state },
            )
        return virtual.use { v ->
            val ui = mutableListOf<DirectorState>()
            val sleeper = ClockSleeper(v.clock)
            val loop = v.director
            v.observe(loop.state) {
                sleeper.sleep(cost)
                ui.add(it)
            }
            loop.focus(chat)
            loop.setPace(Pace.FAST)
            loop.onStep(start)
            v.advanceUntilIdle()
            val changes = v.timeline()
            assertTrue(ui.zipWithNext().all { (before, after) -> before.revealed <= after.revealed })
            assertEquals(changes.last().state, ui.last())
            if (cost > ZERO) assertTrue(ui.size < changes.size, "The collector should have missed intermediate states")
            changes
        }
    }

    private companion object {
        const val ZERO = 0L
        const val UI_COST = 300L
        const val MESSAGES = 20
        const val CAPACITY = 32
        const val BURST = 64
    }
}
