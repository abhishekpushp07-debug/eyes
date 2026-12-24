package studio.apps.chat.media

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import studio.apps.chat.ChatMedia
import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.engine.query.mediaPreview
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppPluginHost

private typealias GridPages = Map<GridItem, PhotoPage>

private const val COVER = 0
private const val MIN_SIDE = 1

@Composable
internal fun liveMediaGrid(
    host: AppPluginHost,
    thread: ThreadId,
) {
    val playback = host.chatPlayback() ?: return
    val media = remember(host, playback) { (host.services as? ChatServices)?.media(host) } ?: return
    val state = playback.session.state.collectAsState()
    val view by remember(state) { derivedStateOf { state.value.view.takeIf { state.value.allowsMedia() } } }
    val current = view ?: return
    val pages = remember(media, thread, current) { gallery(host, media, thread, state.value) }
    val grid =
        remember(pages, media) {
            val expected = pages.values.associateBy { it.item.seq }
            MediaGrid(thread.value, pages.keys.asSequence()) { key ->
                val latest = playback.session.state.value
                val rows = latest.view.items(OpContext.InThread(thread))
                val index = rows.binarySearchBy(key.seq) { it.seq }
                host.chatPlayback() === playback && latest.allowsMedia() &&
                    rows.getOrNull(index) === expected[key.seq]?.item
            }
        }
    mediaTheme(words = host.lex) { galleryContents(host, media, grid, pages) }
}

@Composable
private fun galleryContents(
    host: AppPluginHost,
    media: ChatMedia,
    grid: MediaGrid,
    pages: GridPages,
) {
    var selected by remember(grid) { mutableStateOf<GridItem?>(null) }
    BoxWithConstraints {
        val side = (constraints.maxWidth / MEDIA_COLUMNS).coerceAtLeast(MIN_SIDE)
        val bounds = IntSize(side, side)
        mediaGridView(grid, { selected = it }) { item ->
            val target = pages[item] ?: return@mediaGridView
            media.photos.thumbnail(target, bounds)
        }
    }
    val item = selected ?: return
    val target = pages[item] ?: return
    val close = { selected = null }
    when (item.kind.tab) {
        MediaTab.IMAGES -> openedPicture(host, media.photos, OpenedPage(target), close)
        MediaTab.VOICE -> Dialog(close) { media.voice.bubble(target.thread, target.item, media.transcripts) }
        MediaTab.DOCUMENTS -> Dialog(close) { mediaText(item.label, Modifier.fillMaxWidth()) }
    }
}

private fun gallery(
    host: AppPluginHost,
    media: ChatMedia,
    thread: ThreadId,
    state: SessionState,
): GridPages =
    buildMap {
        for (item in state.view.items(OpContext.InThread(thread))) {
            if (item !is Item.Bubble) continue
            val kind = item.body.gridKind() ?: continue
            val key = ArtworkKey(media.photos.episode, thread, item)
            val label = state.view.mediaPreview(thread, item, host.lex)?.text ?: continue
            if (kind.tab == MediaTab.IMAGES) {
                for ((index, asset) in media.photos.pages(thread, item).withIndex()) {
                    put(GridItem(key, asset.id, kind, asset.caption(label), index), PhotoPage(thread, item, index))
                }
            } else {
                val name = item.body.documentName(label)
                put(GridItem(key, item.seq.toString(), kind, name), PhotoPage(thread, item, COVER))
            }
        }
    }

private fun AssetRef.caption(fallback: String): String = picture?.alt ?: fallback

private fun Body.documentName(fallback: String): String = (this as? Body.Doc)?.name ?: fallback

private fun Body.gridKind(): GridKind? =
    when (this) {
        is Body.Doc -> {
            GridKind.DOCUMENT
        }

        is Body.Media -> {
            when (kind) {
                "photo" -> GridKind.PHOTO
                "scan" -> GridKind.SCAN
                "screenshot" -> GridKind.SCREENSHOT
                "voice" -> GridKind.VOICE
                else -> null
            }
        }

        else -> {
            null
        }
    }
