package studio.apps.chat.media

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.mediaOrigin
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost

internal class PhotoPage(
    val thread: ThreadId,
    val item: Item,
    val page: Int,
)

/** The title root binds the exact actor and returns just the picture capability to chat. */
internal fun SessionPhoneHost<*, *, PhotoServices>.sessionPhotos(
    owner: TitleSession,
    pack: EpisodePack,
): SessionPhotos? {
    if (!attachedTo(owner) || pack.header.title != title.manifest.id) return null
    return SessionPhotos(owner, pack, title.cast, services.images)
}

/** Single UI owner for the active pack. The VM addresses each page. Only the slot touches loaded images. */
internal class SessionPhotos(
    private val session: TitleSession,
    private val pack: EpisodePack,
    private val cast: Cast,
    private val slot: PhotoSlot,
) {
    private val episode = with(pack.header) { EpisodeKey(title, season, this.episode) }
    private val artwork = SessionArtwork(session, pack, cast)
    private val thumbnails = mutableSetOf<String>()
    private var playback: Long? = null

    /** One collection per displayed conversation. Changing playback cancels the old viewer queue. */
    suspend fun observe(
        thread: ThreadId,
        window: IntSize,
        source: (AssetRef) -> IntSize?,
    ) {
        val context = OpContext.InThread(thread)
        session.state.map { it.visiblePlayback() }.distinctUntilChanged().collectLatest { run ->
            if (run == null) return@collectLatest
            val warmed = mutableSetOf<String>()
            var seen = START
            session.selectors.timeline(context).collect { timeline ->
                for (index in seen until timeline.items.size) {
                    val item = timeline.items[index]
                    for (asset in pages(thread, item)) {
                        if (session.state.value.visiblePlayback() != run) return@collect
                        val size = warmSize(asset, warmed, window, source) ?: continue
                        if (session.mediaOrigin(thread, item) != null && warmed.add(asset.id)) {
                            slot.prefetchViewer(asset, size)
                        }
                    }
                }
                seen = timeline.items.size
            }
        }
    }

    private fun warmSize(
        asset: AssetRef,
        warmed: Set<String>,
        window: IntSize,
        source: (AssetRef) -> IntSize?,
    ): IntSize? {
        if (asset.placeholder || asset.id in warmed) return null
        val measured = source(asset) ?: return null
        return slot.viewerSize(window, measured)
    }

    /** Lazy rows enter composition in the cache window. Schedule only after a successful composition. */
    @Composable
    fun thumbnail(
        target: PhotoPage,
        bounds: IntSize,
        modifier: Modifier = Modifier,
    ) {
        val id = ArtworkKey(episode, target.thread, target.item)
        val state = session.state.collectAsState()
        val run by remember(this, id) {
            derivedStateOf {
                state.value.visiblePlayback()?.takeIf { session.mediaOrigin(target.thread, target.item) != null }
            }
        }
        val current = run ?: return
        val asset = pages(target.thread, target.item).getOrNull(target.page) ?: return
        val size = slot.thumbnailSize(bounds) ?: return
        val frame = with(LocalDensity.current) { modifier.size(size.width.toDp(), size.height.toDp()) }
        key(this, current, id, target.page) {
            if (asset.placeholder) {
                artwork.resolve(target.thread, target.item, target.page)?.draw(frame)
            } else {
                SideEffect { enterWindow(target, current, asset, size) }
                val sender = (target.item as? Item.Bubble)?.from
                val name =
                    cast.contacts
                        .firstOrNull { it.id == sender }
                        ?.name
                        .orEmpty()
                val time =
                    target.item.at
                        ?.clock
                        ?.format()
                        .orEmpty()
                val label = MediaA11y.photo(asset.picture?.alt, name, time, LocalMediaWords.current)
                slot.Image(asset, size, frame, label)
            }
        }
    }

    private fun enterWindow(
        target: PhotoPage,
        run: Long,
        asset: AssetRef,
        size: IntSize,
    ) {
        if (session.state.value.visiblePlayback() != run ||
            session.mediaOrigin(target.thread, target.item) == null
        ) {
            return
        }
        if (run != playback) {
            thumbnails.clear()
            playback = run
        }
        if (thumbnails.add(asset.id)) slot.prefetch(asset, size)
    }

    private fun pages(
        thread: ThreadId,
        item: Item,
    ): List<AssetRef> {
        val origin = session.mediaOrigin(thread, item) ?: return emptyList()
        if (origin.episode != episode || origin.contentHash != pack.header.contentHash) return emptyList()
        val body = still(origin.operation, item) ?: return emptyList()
        val assets = pack.header.assetRefs.filter { it.op == origin.operation && it.kind == "image" }
        if (assets.size != body.count) return emptyList()
        return assets
    }

    private fun still(
        operation: Int,
        item: Item,
    ): Body.Media? {
        val message = pack.ops.getOrNull(operation) as? Op.Say ?: return null
        val body = message.body as? Body.Media ?: return null
        return body.takeIf { item is Item.Bubble && body === item.body && body.kind in STILL }
    }

    private fun SessionState.visiblePlayback(): Long? =
        playback.takeIf { status == SessionStatus.PLAYING && !director.locked && director.gate == null }

    private companion object {
        const val START = 0
        val STILL = setOf("photo", "screenshot", "scan")
    }
}
