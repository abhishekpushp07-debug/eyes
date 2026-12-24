package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.RevealLoop
import studio.engine.director.SceneStarts
import studio.engine.director.attention
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.PlaceId
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class AttentionTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val pack = fixture.second

    @Test
    fun onlyMovingToTheNextThreadCanRevealIt() {
        val step = CheckedVm.run(pack, World.start(title, pack))
        val messages = step.emits.filterIsInstance<Emit.ItemAdded>()
        val first = messages.first()
        val next = messages.first { it.context != first.context }
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock) }, { it.state }).use { time ->
            val loop = time.director
            loop.onStep(step)
            time.advance(ZERO)
            loop.unlock(
                loop.state.value.notices
                    .first(),
            )
            time.advanceUntilIdle()
            val waiting = loop.state.value
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            assertEquals(next.item.seq.dec(), waiting.revealed)
            assertEquals(next.context, waiting.notices.last().context)
            loop.focus(next.context)
            time.advanceUntilIdle()
            assertTrue(loop.state.value.revealed >= next.item.seq)
            assertFalse(
                loop.state.value.notices
                    .any { it.context == next.context },
            )
        }
    }

    @Test
    fun scenesStartWithoutNotifyingOrWaiting() {
        val place = PlaceId("desk")
        val scene = Item.SceneHeader(FIRST, null, place)
        val start = title.attention(OpContext.InScene, scene, null)
        assertEquals(SceneStarts(place, FIRST), start.scene)
        assertFalse(start.notify)
        assertFalse(start.waitForFocus)
    }

    private companion object {
        const val FIRST = 1
        const val ZERO = 0L
    }
}
