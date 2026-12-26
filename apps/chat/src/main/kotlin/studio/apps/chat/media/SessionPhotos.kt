package studio.apps.chat.media

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import studio.apps.chat.SessionImages
import studio.apps.chat.live.Receipts
import studio.apps.chat.live.messageTime
import studio.engine.director.DirectorMode
import studio.engine.query.mediaOrigin
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.SessionPhoneHost

/** Only a full-size picture has delayed viewer expiry. Thumbnails use normal cache retention. */
public val LocalPhotoViewer: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** A director pause may leave both the Android lifecycle and the same playback active. */
internal fun SessionState.allowsMedia(): Boolean =
    status == SessionStatus.PLAYING && !director.locked && director.gate == null && director.mode != DirectorMode.PAUSED

/** The title root binds the exact actor and returns just the picture capability to chat. */
internal fun SessionPhoneHost<*, *, PhotoServices>.sessionPhotos(
    owner: TitleSession,
    pack: EpisodePack,
): SessionPhotos? {
    if (!attachedTo(owner) || pack.header.title != title.manifest.id) return null
    return SessionPhotos(owner, pack, title.cast, services.images) { attachedTo(owner) }
}

/** Single UI owner for the active pack. The VM addresses each page. Only the slot touches loaded images. */
@Stable
internal class SessionPhotos(
    private val session: TitleSession,
    private val pack: EpisodePack,
    private val cast: Cast,
    private val slot: PhotoSlot,
    private val attached: () -> Boolean = { true },
) {
    val episode = with(pack.header) { EpisodeKey(title, season, this.episode) }
    private val player = cast.contacts.singleOrNull { it.kind == ContactKind.ME }?.id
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
        val visible = snapshotFlow { attached() }.combine(session.state) { _, state -> state.visiblePlayback() }
        visible.distinctUntilChanged().collectLatest { run ->
            if (run == null) return@collectLatest
            val warmed = mutableSetOf<String>()
            var seen = START
            session.selectors.timeline(context).collect { timeline ->
                for (index in seen until timeline.items.size) {
                    val item = timeline.items[index]
                    for (asset in pages(thread, item)) {
                        if (session.state.value.visiblePlayback() != run) return@collect
                        val size = warmSize(asset, warmed, window, source) ?: continue
                        if (current(thread, item, run) && warmed.add(asset.id)) {
                            slot.prefetchViewer(asset, size)
                        }
                    }
                }
                seen = timeline.items.size
            }
        }
    }

    private fun current(
        thread: ThreadId,
        item: Item,
        run: Long,
    ): Boolean = session.state.value.visiblePlayback() == run && session.mediaOrigin(thread, item) != null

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

    fun unavailable(assetId: String): Boolean = (slot as? SessionImages)?.unavailable(assetId) == true

    /** Lazy rows enter composition in the cache window. Schedule only after a successful composition. */
    @Composable
    fun thumbnail(
        target: PhotoPage,
        bounds: IntSize,
        modifier: Modifier = Modifier,
    ) {
        val id = ArtworkKey(episode, target.thread, target.item)
        val run = visible(target, id) ?: return
        val asset = pages(target.thread, target.item).getOrNull(target.page) ?: return
        val size = slot.thumbnailSize(bounds) ?: return
        val frame = with(LocalDensity.current) { modifier.size(size.width.toDp(), size.height.toDp()) }
        key(this, run, id, target.page) { draw(target, run, PhoneImage(asset), size, frame) }
    }

    @Composable
    private fun visible(
        target: PhotoPage,
        id: ArtworkKey,
    ): Long? {
        val state = session.state.collectAsState()
        val run by remember(this, id) {
            derivedStateOf {
                state.value.visiblePlayback()?.takeIf { session.mediaOrigin(target.thread, target.item) != null }
            }
        }
        return run
    }

    /** Use the same pixel reservation for the thumbnail, its gradient and the viewer's opening bounds. */
    @Composable
    fun bubble(
        target: PhotoPage,
        bounds: IntSize,
        actions: PhotoActions,
        receipts: Receipts? = null,
        modifier: Modifier = Modifier,
    ) {
        val id = ArtworkKey(episode, target.thread, target.item)
        val run = visible(target, id) ?: return
        val item = target.item as? Item.Bubble ?: return
        if (target.page != START || item.body.rendererKey() != "photo") return
        val asset = pages(target.thread, item).singleOrNull() ?: return
        val size = slot.thumbnailSize(bounds) ?: return
        key(this, run, id) {
            val bubble = remember { describe(item) }
            val layer = rememberPhotoTicks(receipts, item.seq.toLong(), bubble.outgoing)
            val guarded =
                actions.copy(
                    ticks = layer,
                    current = { current(target.thread, item, run) && actions.current() },
                )
            val reserved = with(LocalDensity.current) { DpSize(size.width.toDp(), size.height.toDp()) }
            photoBubbleView(bubble, reserved, guarded, modifier) {
                draw(target, run, PhoneImage(asset), size, Modifier.fillMaxSize())
            }
        }
    }

    private fun describe(item: Item.Bubble) =
        PhotoBubble(
            time =
                item.messageTime
                    ?.clock
                    ?.format()
                    .orEmpty(),
            outgoing = item.from == player,
            caption = (item.body as? Body.Media)?.caption,
            forwarded = item.meta.forwarded,
        )

    @Composable
    private fun draw(
        target: PhotoPage,
        current: Long,
        image: PhoneImage,
        size: IntSize,
        frame: Modifier,
    ) {
        val asset = image.ref
        if (asset.placeholder) {
            artwork.resolve(target.thread, target.item, target.page)?.draw(frame)
        } else {
            SideEffect { enterWindow(target, current, asset, size) }
            val sender = (target.item as? Item.Bubble)?.from
            val name = cast.mediaSender(target.thread, sender).orEmpty()
            val time =
                (target.item as? Item.Bubble)
                    ?.messageTime
                    ?.clock
                    ?.format()
                    .orEmpty()
            val label = MediaA11y.photo(asset.picture?.alt, name, time, LocalMediaWords.current)
            slot.Image(image, size, frame, label)
        }
    }

    private fun enterWindow(
        target: PhotoPage,
        run: Long,
        asset: AssetRef,
        size: IntSize,
    ) {
        if (!current(target.thread, target.item, run)) return
        if (run != playback) {
            thumbnails.clear()
            playback = run
        }
        if (thumbnails.add(asset.id)) slot.prefetch(asset, size)
    }

    @Composable
    fun fullImage(
        target: PhotoPage,
        window: IntSize,
        modifier: Modifier,
    ) {
        val id = ArtworkKey(episode, target.thread, target.item)
        val run = visible(target, id) ?: return
        val asset = pages(target.thread, target.item).getOrNull(target.page) ?: return
        val size = slot.viewerSize(window, asset.displaySize()) ?: return
        key(this, run, id, target.page) {
            CompositionLocalProvider(LocalPhotoViewer provides true) {
                if (asset.placeholder) {
                    artwork.resolve(target.thread, target.item, target.page)?.draw(modifier)
                } else {
                    slot.Image(PhoneImage(asset), size, modifier, asset.picture?.alt)
                }
            }
        }
    }

    fun pages(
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

    @Composable
    fun visibleLoop(page: PhotoPage): AssetRef? {
        val id = ArtworkKey(episode, page.thread, page.item)
        visible(page, id) ?: return null
        return loopAsset(page)
    }

    fun loopAsset(page: PhotoPage): AssetRef? {
        if (page.page != START || session.state.value.visiblePlayback() == null) return null
        val message = page.item as? Item.Bubble ?: return null
        if ((message.body as? Body.Media)?.kind != "video.loop") return null
        return pages(page.thread, message).singleOrNull()
    }

    private fun SessionState.visiblePlayback(): Long? = playback.takeIf { attached() && allowsMedia() }

    private companion object {
        const val START = 0
        val STILL = setOf("photo", "screenshot", "scan", "location.pin", "video.loop")
    }
}
