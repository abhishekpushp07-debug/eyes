package studio.engine

import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.Director
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.World
import kotlin.test.Test
import kotlin.test.assertTrue

private const val EMPTY = 0

internal class DirectorContractTest {
    private class Stub : Director {
        override val state = MutableStateFlow(DirectorState())
        private var last = EMPTY

        override fun onStep(step: Step) {
            last = step.world.seq
        }

        override fun hurry() {
            val current = state.value
            state.value = current.copy(revealed = current.revealed.inc().coerceAtMost(last))
        }

        override fun focus(ctx: Ctx?) = Unit

        override fun setPace(pace: Pace) = Unit

        override fun pause() = Unit

        override fun resume() = Unit
    }

    @Test
    fun visiblePrefixOnlyAdvancesThroughDecidedItems() {
        val (title, pack) = sample()
        val director: Director = Stub()
        var step = CheckedVm.run(pack, World.start(title, pack))
        var highest = EMPTY
        repeat(INPUT_LIMIT) {
            director.onStep(step)
            repeat(step.world.seq.inc()) {
                director.hurry()
                val now = director.state.value.revealed
                assertTrue(now in highest..step.world.seq)
                highest = now
            }
            assertTrue(highest == step.world.seq)
            val next = firstRightInput(pack, step.block) ?: return
            step = validStep(pack, step.world, next)
        }
        error("Episode failed to finish")
    }
}
