package studio.apps.chat.media

import studio.engine.director.RevealedWorld
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext

/**
 * Use the verified pack instance passed to the VM and the director's exact reveal prefix for this snapshot.
 * Recreate the lookup after a replay. A reused sequence cannot authorize an earlier run's emission.
 */
internal class RevealedArtwork private constructor(
    private val pack: EpisodePack,
    private val world: World,
    private val revealed: (OpContext.InThread, Item.Bubble) -> Boolean,
) {
    constructor(pack: EpisodePack, world: World, view: RevealedWorld) :
        this(pack, world, { thread, item -> item.seq <= view.revealed && view.items(thread).containsInstance(item) })

    constructor(pack: EpisodePack, world: World, revealed: Set<ArtworkKey>) :
        this(pack, world, { thread, item -> ArtworkKey(world.episode, thread.id, item) in revealed })

    fun resolve(
        event: Emit.ItemAdded,
        page: Int,
    ): PackArtwork? {
        val origin = event.mediaOrigin ?: return null
        if (event.pc != null && event.pc != origin.operation) return null
        val thread = event.context as? OpContext.InThread ?: return null
        val bubble = event.item as? Item.Bubble ?: return null
        if (origin.episode != world.episode || !revealed(thread, bubble)) return null
        if (world.threads[thread.id]?.items?.containsInstance(bubble) != true) return null
        return pack.artwork(origin, thread.id, bubble, world.cast, page)
    }
}

/** A replay can reuse the sequence, but never the exact item instance. */
private fun List<Item>.containsInstance(item: Item): Boolean = getOrNull(binarySearchBy(item.seq) { it.seq }) === item
