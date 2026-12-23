package studio.engine.query

import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.Op

/** A reveal is valid only in the episode and conversation that produced the item. */
internal data class MediaItemKey(
    val episode: EpisodeKey,
    val thread: ThreadId,
    val seq: Int,
)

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
    val index = items.binarySearchBy(key.seq) { it.seq }
    return when (val row = items.getOrNull(index)) {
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
