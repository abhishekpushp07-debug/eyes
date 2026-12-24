package studio.engine

import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.director.RevealedWorld
import studio.engine.vm.Block
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

private const val THREADS = 2
private const val LAST = 10
private const val LIMIT = 6

internal class RevealedTest {
    @Test
    fun anOfferIsHiddenUntilTheLastItemInItsStep() {
        val world =
            episodeOneAt {
                it.world.pending.offers
                    .isNotEmpty()
            }.world
        assertEquals(emptySet(), RevealedWorld(world, world.seq.dec()).offers.keys.toSet())
        assertEquals(world.pending.offers, RevealedWorld(world, world.seq).offers)
    }

    @Test
    fun prefixesShareItemsAndHideThePendingPrompt() {
        val pack = sample(referenceId).second
        val source = episodeOneAt { it.block is Block.NeedsChoice }.world
        val ids = source.threads.keys.take(THREADS)
        assertEquals(THREADS, ids.size)
        val lists =
            (THREADS.dec()..LAST).map { Item.PlayerAction(it, null, it.toString()) }.groupBy {
                ids[
                    it.seq %
                        THREADS,
                ]
            }
        val threads = lists.mapValues { ThreadState(it.value.toPersistentList()) }.toPersistentMap()
        val world = source.copy(seq = LAST, threads = threads)
        val view = RevealedWorld(world, LIMIT, pack)
        for ((id, messages) in lists) {
            val prefix = view.items(OpContext.InThread(id))
            assertEquals<List<Item>>(messages.filter { it.seq <= LIMIT }, prefix)
            assertSame<Item>(messages.first(), prefix.first())
            assertFailsWith<IndexOutOfBoundsException> { prefix[prefix.size] }
        }
        assertNull(view.interaction)
        assertNull(RevealedWorld(world, LAST.dec(), pack).interaction)
        assertNotNull(RevealedWorld(world, LAST, pack).interaction)
    }
}
