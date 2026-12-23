package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Stats
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class StatsCounterTest {
    @Test
    fun recordsTwoToolMistakesAndOnePartialProofOnMini() {
        val (title, pack) = sample()
        var step = Vm.run(pack, World.start(title, pack))
        val planned = mutableMapOf<Int, ChoiceResult>()
        val tools =
            pack.interactions.indices
                .filter { index ->
                    pack.interactions[index].let {
                        it.present == Presentation.TOOL &&
                            it.options.any { option -> option.result == ChoiceResult.WRONG }
                    }
                }.take(WRONG)
        assertEquals(WRONG, tools.size)
        tools.forEach { planned[it] = ChoiceResult.WRONG }
        val proof = pack.interactions.indexOfFirst { it.present == Presentation.PROOF }
        planned[proof] = ChoiceResult.PARTIAL
        repeat(INPUT_LIMIT) { index ->
            val choice = (step.block as? Block.NeedsChoice)?.interaction
            val result = if (choice == null) null else planned.remove(choice)
            val input =
                if (choice == null || result == null) {
                    firstRightInput(pack, step.block)
                } else {
                    Input.Choose(choice, pack.interactions[choice].options.indexOfFirst { it.result == result })
                }
            if (input == null) {
                assertEquals(Status.ENDED, step.world.status)
                assertEquals(emptyMap(), planned)
                assertStats(step.world, index, tools + proof)
                return
            }
            step = validStep(pack, step.world, input)
        }
        error("Mini stats run did not reach its ending")
    }

    private fun assertStats(
        world: World,
        inputs: Int,
        interactions: List<Int>,
    ) {
        val stats: Stats = world.stats
        assertEquals(inputs, stats.inputs)
        assertEquals(WRONG, stats.wrong)
        assertEquals(PARTIAL, stats.proofsPartial)
        assertEquals(PARTIAL, stats.proofsRight)
        for (interaction in interactions) assertEquals(WRONG, stats.attempts[interaction])
        assertEquals(world.inventory.pins.size, stats.pinsHeld)
        assertEquals(stats, assertNotNull(world.result).stats)
    }

    private companion object {
        const val WRONG = 2
        const val PARTIAL = 1
    }
}
