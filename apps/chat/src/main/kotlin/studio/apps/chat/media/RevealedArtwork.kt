package studio.apps.chat.media

import studio.engine.vm.Emit
import studio.engine.vm.MediaOrigin
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

/** A reveal belongs to the emitted instance. Replays can reuse all of its fields, including seq. */
internal class ArtworkKey(
    val episode: EpisodeKey,
    val thread: ThreadId,
    private val item: Item,
) {
    val seq: Int get() = item.seq

    override fun equals(other: Any?): Boolean =
        other is ArtworkKey && episode == other.episode && thread == other.thread && item === other.item

    override fun hashCode(): Int = (episode.hashCode() * PRIME + thread.hashCode()) * PRIME + item.seq

    private companion object {
        const val PRIME = 31
    }
}

/**
 * Use the verified pack instance passed to the VM and the director's exact reveal set for this snapshot.
 * Recreate the lookup after a replay. A reused sequence cannot authorize an earlier run's emission.
 */
internal class RevealedArtwork(
    private val pack: EpisodePack,
    private val world: World,
    private val revealed: Set<ArtworkKey>,
) {
    fun resolve(
        event: Emit.ItemAdded,
        page: Int,
    ): PackArtwork? {
        val origin = event.mediaOrigin ?: return null
        val bubble = current(event) ?: return null
        if (!matches(origin, bubble)) return null
        val sender = world.cast.contacts.firstOrNull { it.id == bubble.from } ?: return null
        val time =
            bubble.at
                ?.clock
                ?.format()
                .orEmpty()
        return PackArtwork.resolve(pack, origin.operation, page, sender.name, time)
    }

    private fun current(event: Emit.ItemAdded): Item.Bubble? {
        val thread = (event.context as? OpContext.InThread)?.id ?: return null
        val key = ArtworkKey(world.episode, thread, event.item)
        if (key !in revealed) return null
        val items = world.threads[thread]?.items ?: return null
        val index = items.binarySearchBy(key.seq) { it.seq }
        val bubble = items.getOrNull(index) as? Item.Bubble ?: return null
        return bubble.takeIf { it === event.item }
    }

    private fun inEpisode(origin: MediaOrigin): Boolean {
        val header = pack.header
        if (header.release || header.contentHash.isBlank() || origin.contentHash != header.contentHash) return false
        val episode = EpisodeKey(header.title, header.season, header.episode)
        return origin.episode == episode && world.episode == episode
    }

    private fun matches(
        origin: MediaOrigin,
        bubble: Item.Bubble,
    ): Boolean {
        if (!inEpisode(origin)) return false
        val message = pack.ops.getOrNull(origin.operation) as? Op.Say ?: return false
        val media = message.body as? Body.Media ?: return false
        if (message.from != bubble.from || media !== bubble.body) return false
        // A missing loaded page would shift the remaining placeholder indices.
        return pack.header.assetRefs.count { it.op == origin.operation && it.kind == "image" } == media.count
    }
}
