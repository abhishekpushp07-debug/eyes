package studio.apps.chat.media

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import studio.apps.chat.ChatMedia
import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.live.ChatCues
import studio.apps.chat.live.Receipts
import studio.apps.chat.live.rememberChatCues
import studio.apps.chat.live.rememberDirectorReceipts
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.saveMessage
import studio.engine.query.mediaPreview
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.phone.plugin.AppPluginHost

private const val START = 0
private const val FIRST = 1
private const val MAX_SIDE = 4096
private const val DEFAULT_W = 4
private const val DEFAULT_H = 3

internal class MediaOwner(
    val media: ChatMedia,
    val receipts: Receipts,
    val rides: RevealedRides = RevealedRides(),
)

internal val LocalMedia = staticCompositionLocalOf<MediaOwner?> { null }

/** The decoder caps the output at the original. Preserve aspect until the source header is available. */
internal fun AssetRef.displaySize(): IntSize {
    val width = aspect.substringBefore(':').toIntOrNull()?.takeIf { it > START } ?: DEFAULT_W
    val height = aspect.substringAfter(':').toIntOrNull()?.takeIf { it > START } ?: DEFAULT_H
    val factor = MAX_SIDE.toDouble() / maxOf(width, height)
    return IntSize((width * factor).toInt().coerceAtLeast(FIRST), (height * factor).toInt().coerceAtLeast(FIRST))
}

/** All visible rows share one voice binding, one prefetch queue and one pair of receipt observers. */
@Composable
internal fun rememberChatMedia(
    host: AppPluginHost,
    thread: ThreadId,
    window: IntSize,
): ProvidedValue<*> {
    val active = host.chatPlayback() ?: return LocalMedia provides null
    val receipts = rememberDirectorReceipts(active, thread)
    val owner =
        remember(host, active, receipts) {
            (host.services as? ChatServices)?.media(host)?.let { MediaOwner(it, receipts) }
        }
    LaunchedEffect(owner, thread) {
        val rides = owner?.rides ?: return@LaunchedEffect
        val context = OpContext.InThread(thread)
        active.session.state.collect { state ->
            if (active.owns(state)) rides.consume(state.view.items(context))
        }
    }
    LaunchedEffect(owner, thread, window) {
        if (window != IntSize.Zero) owner?.media?.photos?.observe(thread, window, AssetRef::displaySize)
    }
    return LocalMedia provides owner
}

@Composable
internal fun liveRide(item: Item.Pill) {
    val name = item.event.fields["who"] ?: return
    val ride = LocalMedia.current?.rides?.card(item) ?: return
    registeredRow("ride", intrinsicRide) { rideCardView(name, ride) }
}

@Stable
private class Attachment(
    val host: AppPluginHost,
    val page: PhotoPage,
    val owner: MediaOwner,
    val reservation: MediaReservation,
    val select: () -> Unit,
) : InstalledRow {
    override val key = reservation.key
    override val bounds = reservation.measure()
    val media get() = owner.media
    val item get() = page.item
    val thread get() = page.thread
    val body get() = reservation.body
    val size = IntSize(bounds.width, bounds.height)
    val label get() =
        host
            .chatPlayback()
            ?.session
            ?.state
            ?.value
            ?.view
            ?.mediaPreview(thread, item, host.lex)
            ?.text
}

internal fun attachmentEntry(draw: String): InstalledEntry =
    entry { row ->
        when (draw) {
            "photo", "album" -> mountedPicture(row)
            "loop" -> sessionLoop(row.media, row.page, row.size, Studio.reduceMotion)
            "voice" -> mountedVoice(row)
            "forward" -> liveForward(row.host, row.thread, row.item)
            "doc" -> mountedFile(row)
            "location" -> mountedLocation(row)
            else -> unavailable(row)
        }
    }

private fun entry(draw: @Composable (Attachment) -> Unit) =
    InstalledEntry(
        render = { if (it is Attachment) draw(it) },
        reserve = InstalledRow::bounds,
    )

@Composable
internal fun liveAttachment(
    host: AppPluginHost,
    thread: ThreadId,
    item: Item.Bubble,
    widthPx: Int,
    select: () -> Unit = {},
) {
    val owner = LocalMedia.current ?: return
    val density = LocalDensity.current.density
    val id = ArtworkKey(owner.media.photos.episode, thread, item)
    val slot =
        remember(owner, host, id, widthPx, density, select) {
            val asset =
                owner.media.photos
                    .pages(thread, item)
                    .firstOrNull()
            val aspect = asset?.displaySize()?.let { PixelSize(it.width, it.height) } ?: PixelSize(START, START)
            val reservation = MediaReservation(item.body, widthPx, density, aspect)
            val row = Attachment(host, PhotoPage(thread, item, START), owner, reservation, select)
            owner.media.bodies.resolve(row)
        }
    slot.draw()
}

@Composable
private fun mountedPicture(row: Attachment) {
    val photos = row.media.photos
    val pages = remember(row) { photos.pages(row.thread, row.item) }
    if (pages.isEmpty()) return unavailable(row)
    val key = ArtworkKey(photos.episode, row.thread, row.item)
    var opened by remember(row.host, key) { mutableStateOf<OpenedPage?>(null) }
    if (pages.size == FIRST) {
        val actions = PhotoActions({ opened = OpenedPage(row.page, listOf(it)) }, row.select)
        photos.bubble(row.page, row.size, actions, row.owner.receipts)
    } else {
        val places = remember(pages.size) { List(pages.size) { PhotoPlace() } }
        albumGrid(pages.size, { opened = OpenedPage(PhotoPage(row.thread, row.item, it), places) }) { index ->
            photos.thumbnail(PhotoPage(row.thread, row.item, index), row.size, Modifier.pictureAt(places[index]))
        }
    }
    opened?.let { openedPicture(row.host, photos, it) { opened = null } }
}

@Immutable
internal class OpenedPage(
    val target: PhotoPage,
    val places: List<PhotoPlace> = emptyList(),
) {
    val origin get() = places.getOrNull(target.page)
}

@Composable
internal fun openedPicture(
    host: AppPluginHost,
    photos: SessionPhotos,
    page: OpenedPage,
    close: () -> Unit,
) {
    val target = page.target
    val assets = photos.pages(target.thread, target.item)
    if (target.page !in assets.indices) return
    val item = target.item as? Item.Bubble ?: return
    val scope = rememberCoroutineScope()
    val cues = rememberChatCues(host)
    val properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    val container = LocalWindowInfo.current.containerSize
    LocalViewerCoverage.current?.cover()
    Dialog(close, properties) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val window = IntSize(constraints.maxWidth, constraints.maxHeight).photoWindow(container)
            val save: (PhotoPage) -> Unit = { selected ->
                scope.launch(start = CoroutineStart.UNDISPATCHED) { host.savePhoto(photos, selected, cues) }
            }
            val saving = host.saving(target)
            if (assets.size > FIRST) {
                val pictures = remember(assets, window) { assets.map { ZoomState(it.displaySize(), window) } }
                albumViewer(
                    OpenedAlbum(pictures, target.page, item.albumKind(), page.places),
                    close,
                    controls = { pager, leave ->
                        albumControls(host, photos, target, pager, AlbumActions(leave, save, saving))
                    },
                ) { index ->
                    photos.fullImage(PhotoPage(target.thread, item, index), window, Modifier.fillMaxSize())
                }
            } else {
                host.singlePicture(photos, page, window, AlbumActions(close, save, saving))
            }
        }
    }
}

internal fun Item.Bubble.albumKind() =
    when ((body as? Body.Media)?.kind) {
        "scan" -> AlbumKind.SCAN
        "screenshot" -> AlbumKind.SCREENSHOT
        else -> AlbumKind.PHOTO
    }

internal suspend fun AppPluginHost.savePhoto(
    photos: SessionPhotos,
    target: PhotoPage,
    cues: ChatCues,
) {
    val active = chatPlayback() ?: return
    val state = active.session.state.value
    if (!state.allowsMedia() || photos.pages(target.thread, target.item).getOrNull(target.page) == null) return
    saveMessage(MessageTarget(target.thread, target.item.seq.toLong()), cues)
}

@Composable
private fun mountedVoice(row: Attachment) {
    val voice = row.media.voice
    if (voice.resolve(row.thread, row.item) == null) {
        unavailable(row)
    } else {
        voice.bubble(row.thread, row.item, row.media.transcripts)
    }
}

@Composable
private fun mountedFile(row: Attachment) {
    val file = row.body as? Body.Doc ?: return unavailable(row)
    if (file.asset == null) messageDocument(file.name, row.host.lex) else liveDocument(row.host, row.page, file.name)
}

@Composable
private fun mountedLocation(row: Attachment) {
    val body = row.body as? Body.Media ?: return unavailable(row)
    val label = body.caption.ifBlank { row.host.lex.text(LexKeys.CHAT_LOCATION) }
    val photos = row.media.photos
    val asset = photos.pages(row.thread, row.item).firstOrNull()?.takeIf(row.media::drawable)
    val tile = remember(label, asset) { LocationCard.tile(label, asset?.id) }
    locationCardView(label, tile) { photos.thumbnail(row.page, row.size) }
}

@Composable
private fun unavailable(row: Attachment) {
    val size = with(LocalDensity.current) { DpSize(row.size.width.toDp(), row.size.height.toDp()) }
    val voice = (row.body as? Body.Media)?.takeIf { row.reservation.key == "voice" }
    val label = row.label ?: row.host.lex.text(LexKeys.MEDIA_ATTACHMENT)
    assetUnavailableView(size, label, transcript = voice?.let { Transcript(it.transcript) })
}
