package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import studio.apps.chat.live.messageTime
import studio.engine.query.mediaOrigin
import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.phone.media.mediaSender

/** A reveal belongs to the emitted instance. Replays can reuse all of its fields, including seq. */
@Immutable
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
        return pack.artwork(origin, thread, item, cast, page)
    }
}

internal fun EpisodePack.artwork(
    origin: MediaOrigin,
    thread: ThreadId,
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
    val sender = cast.mediaSender(thread, bubble.from) ?: return null
    val time =
        bubble.messageTime
            ?.clock
            ?.format()
            .orEmpty()
    return PackArtwork.resolve(this, origin.operation, page, sender, time)
}

private fun EpisodePack.allowsPlaceholder(origin: MediaOrigin): Boolean =
    !header.release &&
        header.contentHash.isNotBlank() &&
        origin.contentHash == header.contentHash &&
        origin.episode == EpisodeKey(header.title, header.season, header.episode)
