package studio.engine.query

import studio.engine.director.RevealedWorld
import studio.engine.edit.worded
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

/** Replays can recreate a value-equal item at the same sequence. Authorize only the delivered instance. */
internal class MediaItemKey(
    val episode: EpisodeKey,
    val thread: ThreadId,
    private val item: Item,
) {
    val seq: Int get() = item.seq

    fun matches(row: Item): Boolean = item === row

    override fun equals(other: Any?): Boolean =
        other is MediaItemKey && episode == other.episode && thread == other.thread && matches(other.item)

    override fun hashCode(): Int = (episode.hashCode() * PRIME + thread.hashCode()) * PRIME + seq

    private companion object {
        const val PRIME = 31
    }
}

/**
 * Read only from the revealed world's thread. A sequence number identifies an emitted item,
 * never a script operation or pack asset. Additional metadata must share the same reveal scope.
 */
internal fun MediaProjection.revealedItem(
    world: World,
    key: MediaItemKey,
    revealedKeys: Set<MediaItemKey>,
    details: (MediaItemKey) -> MediaDetails = { MediaDetails() },
): MediaPreview? {
    if (key.episode != world.episode || key !in revealedKeys) return null
    val items = world.threads[key.thread]?.items ?: return null
    return previewIn(items, key, details)
}

/** A director notice can arrive before its item. Only the actual thread prefix can authorize details. */
internal fun MediaProjection.revealedItem(
    view: RevealedWorld,
    key: MediaItemKey,
    details: (MediaItemKey) -> MediaDetails = { MediaDetails() },
): MediaPreview? {
    if (key.episode != view.raw.episode || key.seq > view.revealed) return null
    val context = OpContext.InThread(key.thread)
    return previewIn(view.items(context), key, details, view.worded(context))
}

private fun MediaProjection.previewIn(
    items: List<Item>,
    key: MediaItemKey,
    details: (MediaItemKey) -> MediaDetails,
    worded: List<Item> = items,
): MediaPreview? {
    val row = worded.row(key.seq) ?: return null
    if (!key.matches(row) && items.row(key.seq)?.let(key::matches) != true) return null
    return when (row) {
        is Item.Bubble -> {
            revealed(true, { details(key) }) {
                Op.Say(row.from, row.body, row.at, row.meta)
            }
        }

        is Item.Pill -> {
            revealed(true) { Op.Sys(row.event, row.at) }
        }

        else -> {
            null
        }
    }
}

private fun List<Item>.row(seq: Int): Item? = getOrNull(binarySearchBy(seq) { it.seq })
