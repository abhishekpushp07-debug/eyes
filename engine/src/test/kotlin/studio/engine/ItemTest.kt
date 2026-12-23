package studio.engine

import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.engine.world.append
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.testkit.Bench
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class ItemTest {
    @Test fun sequenceIsSharedByThreadsAndScenes() {
        val (title, pack) = sample()
        val initial = World.start(title, pack)
        val left = OpContext.InThread(ThreadId("left"))
        val right = OpContext.InThread(ThreadId("right"))
        var state = initial
        for (context in listOf(left, right, left)) {
            state = state.copy(context = context).append(Item.PlayerAction(state.nextSeq, null, "tap"))
        }
        val a = state.threads.getValue(left.id).items
        val b = state.threads.getValue(right.id).items
        assertEquals(listOf(FIRST, THIRD), a.map { it.seq })
        assertEquals(listOf(SECOND), b.map { it.seq })
        val beats = mutableListOf("scene")
        val item = Item.Narration(state.nextSeq, null, beats)
        val scene = state.copy(context = OpContext.InScene).append(item)
        beats.clear()
        assertEquals(listOf("scene"), item.beats.toList())
        assertEquals(item, scene.timelines.getValue(OpContext.InScene).single())
        assertTrue(initial.threads[left.id] == null)
    }

    @Test fun appendsUseASharedPersistentTail() {
        var base = ThreadState()
        repeat(LENGTH) { i -> base = base.append(Item.PlayerAction(i.inc(), null, "tap")) }
        Bench.assertUnder("append 100 items", BUDGET_MS) {
            var state = base
            repeat(BATCH) { i -> state = state.append(Item.PlayerAction(LENGTH + i.inc(), null, "tap")) }
            assertEquals(LENGTH + BATCH, state.items.size)
        }
        assertEquals(LENGTH, base.items.size)
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val LENGTH = 5000
        const val BATCH = 100
        const val BUDGET_MS = 1
    }
}
