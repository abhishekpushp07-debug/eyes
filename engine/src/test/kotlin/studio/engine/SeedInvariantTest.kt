package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.vm.Invariants
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SeedInvariantTest {
    @Test
    fun historyHasASeparateOrderedRangeAndNeverConsumesALiveNumber() {
        val (title, pack) = sample()
        val world = World.start(title, pack)
        val key = ThreadId("old-desk")
        val history = world.threads.getValue(key)
        val first = history.items.first() as Item.Bubble
        val last = history.items.last() as Item.Bubble
        assertTrue(first.seq < last.seq && last.seq < ZERO)
        assertEquals(ZERO, world.seq)
        assertTrue(Invariants.check(pack, world).isEmpty())

        fun rejected(candidate: World) = assertEquals(listOf("sequence"), Invariants.check(pack, candidate))

        fun invalid(vararg entries: Item) =
            rejected(world.copy(threads = world.threads.putting(key, history.copy(items = persistentListOf(*entries)))))

        invalid(last, first)
        invalid(first, first)
        invalid(first.copy(seq = ZERO))
        invalid(first.copy(seq = world.nextSeq))
        invalid(first.copy(at = null))
        invalid(first.copy(from = ContactId("absent")))
        invalid(Item.PinDrop(first.seq, first.at, pack.pins.first().id))
        rejected(world.copy(timelines = world.timelines.putting(OpContext.InScene, persistentListOf(last))))
        rejected(world.copy(threads = world.threads.putting(ThreadId("other"), ThreadState(persistentListOf(first)))))
        rejected(world.copy(seq = last.seq))
    }

    private companion object {
        const val ZERO = 0
    }
}
