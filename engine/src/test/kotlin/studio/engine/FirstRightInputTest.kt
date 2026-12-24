package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.World
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class FirstRightInputTest {
    @Test
    fun boundEpisodeTakesEveryOfferAndOptionalQuestionBeforeAdvancing() {
        val first = play()
        assertEquals(ACTIONS, first.size)
        assertEquals(first, play())
    }

    private fun play(): List<Pair<Input, String>> {
        val (title, pack) = sample(referenceId, FIRST)
        var step = CheckedVm.run(pack, World.start(title, pack))
        val path = mutableListOf<Pair<Input, String>>()
        var tookPin = false
        var tookOptional = false
        while (step.block != Block.Ended) {
            assertTrue(path.size < ACTIONS, "The bound first episode did not finish")
            val input = assertNotNull(firstRightInput(pack, step))
            val pending = step.world.pending
            when {
                pending.offers.isNotEmpty() -> {
                    assertTrue(assertIs<Input.PinIt>(input).pin in pending.offers)
                    tookPin = true
                }

                pending.optional.isNotEmpty() -> {
                    assertTrue(assertIs<Input.Choose>(input).interaction in pending.optional)
                    tookOptional = true
                }
            }
            step = validStep(pack, step.world, input)
            path += input to WorldHash.of(step.world)
        }
        assertTrue(tookPin && tookOptional)
        assertNotNull(step.world.result)
        return path
    }

    private companion object {
        const val FIRST = 1
        const val ACTIONS = 36
    }
}
