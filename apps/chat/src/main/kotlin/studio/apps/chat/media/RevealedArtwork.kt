package studio.apps.chat.media

import studio.engine.director.RevealedWorld
import studio.engine.query.mediaOrigin
import studio.engine.session.TitleSession
import studio.engine.vm.Emit
import studio.engine.vm.MediaOrigin
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.Cast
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

    /** A replay can leave a prefix for the old world in flight. Both snapshots must contain this item. */
    fun revealedIn(
        world: World,
        view: RevealedWorld,
    ): Boolean = seq <= view.revealed && presentIn(view.items(OpContext.InThread(thread))) && belongsTo(world)

    fun belongsTo(world: World): Boolean =
        episode == world.episode && world.threads[thread]?.items?.let(::presentIn) == true

    private fun presentIn(items: List<Item>): Boolean {
        val index = items.binarySearchBy(seq) { it.seq }
        return items.getOrNull(index) === item
    }

    override fun equals(other: Any?): Boolean =
        other is ArtworkKey && episode == other.episode && thread == other.thread && item === other.item

    override fun hashCode(): Int = (episode.hashCode() * PRIME + thread.hashCode()) * PRIME + item.seq

    private companion object {
        const val PRIME = 31
    }
}

/**
 * Use the verified pack instance passed to the VM and the director's exact reveal prefix for this snapshot.
 * Recreate the lookup after a replay. A reused sequence cannot authorize an earlier run's emission.
 */
internal class RevealedArtwork private constructor(
    private val pack: EpisodePack,
    private val world: World,
    private val revealed: (ArtworkKey) -> Boolean,
) {
    constructor(pack: EpisodePack, world: World, view: RevealedWorld) :
        this(pack, world, { it.revealedIn(world, view) })

    constructor(pack: EpisodePack, world: World, revealed: Set<ArtworkKey>) :
        this(pack, world, { it in revealed && it.belongsTo(world) })

    fun resolve(
        event: Emit.ItemAdded,
        page: Int,
    ): PackArtwork? {
        val origin = event.mediaOrigin ?: return null
        if (event.pc != null && event.pc != origin.operation) return null
        val bubble = current(event) ?: return null
        if (origin.episode != world.episode) return null
        return pack.artwork(origin, bubble, world.cast, page)
    }

    private fun current(event: Emit.ItemAdded): Item.Bubble? {
        val thread = (event.context as? OpContext.InThread)?.id ?: return null
        val key = ArtworkKey(world.episode, thread, event.item)
        if (!revealed(key)) return null
        return event.item as? Item.Bubble
    }
}

/** Use the session's own VM address. A selector item carries no pack operation by itself. */
internal class SessionArtwork(
    private val session: TitleSession,
    private val pack: EpisodePack,
    private val cast: Cast,
) {
    fun resolve(
        thread: ThreadId,
        item: Item,
        page: Int,
    ): PackArtwork? {
        if (item !is Item.Bubble) return null
        val origin = session.mediaOrigin(thread, item) ?: return null
        return pack.artwork(origin, item, cast, page)
    }
}

private fun EpisodePack.artwork(
    origin: MediaOrigin,
    bubble: Item.Bubble,
    cast: Cast,
    page: Int,
): PackArtwork? {
    if (!allowsPlaceholder(origin)) return null
    val message = ops.getOrNull(origin.operation) as? Op.Say ?: return null
    val media = message.body as? Body.Media ?: return null
    if (message.from != bubble.from || media !== bubble.body) return null
    // A missing loaded page would shift the remaining placeholder indices.
    if (header.assetRefs.count { it.op == origin.operation && it.kind == "image" } != media.count) return null
    val sender = cast.contacts.firstOrNull { it.id == bubble.from } ?: return null
    val time =
        bubble.at
            ?.clock
            ?.format()
            .orEmpty()
    return PackArtwork.resolve(this, origin.operation, page, sender.name, time)
}

private fun EpisodePack.allowsPlaceholder(origin: MediaOrigin): Boolean =
    !header.release &&
        header.contentHash.isNotBlank() &&
        origin.contentHash == header.contentHash &&
        origin.episode == EpisodeKey(header.title, header.season, header.episode)
