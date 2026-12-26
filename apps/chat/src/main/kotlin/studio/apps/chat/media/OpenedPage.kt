package studio.apps.chat.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import studio.apps.chat.chatPlayback
import studio.engine.query.mediaOrigin
import studio.ui.phone.plugin.AppPluginHost

@Stable
internal class OpenedPage(
    val target: PhotoPage,
    val origin: PhotoBounds? = null,
) {
    var settledPage by mutableIntStateOf(target.page)
        private set

    @Composable
    fun trackPage(index: Int) {
        SideEffect { settledPage = index }
    }
}

/** Save only a cursor. Recheck the current reveal and the exact pack page on both sides of recreation. */
@Composable
internal fun rememberPicture(
    host: AppPluginHost,
    photos: SessionPhotos,
    source: PhotoPage,
): MutableState<OpenedPage?> {
    val key = ArtworkKey(photos.episode, source.thread, source.item)
    val saver =
        remember(host, photos, key) {
            Saver<MutableState<OpenedPage?>, List<String>>(
                save = { state -> state.value?.let { host.cursor(photos, source, it.settledPage) } },
                restore = { saved ->
                    val page = saved.lastOrNull()?.toIntOrNull() ?: return@Saver null
                    if (saved != host.cursor(photos, source, page)) return@Saver null
                    mutableStateOf(OpenedPage(PhotoPage(source.thread, source.item, page)))
                },
            )
        }
    return rememberSaveable(host, photos, key, saver = saver) { mutableStateOf(null) }
}

private fun AppPluginHost.cursor(
    photos: SessionPhotos,
    source: PhotoPage,
    page: Int,
): List<String>? {
    val session = chatPlayback()?.session ?: return null
    val origin = session.mediaOrigin(source.thread, source.item) ?: return null
    if (origin.contentHash.isBlank()) return null
    val asset = photos.pages(source.thread, source.item).getOrNull(page) ?: return null
    return listOf(
        session.state.value.playback
            .toString(),
        origin.episode.title.value,
        origin.episode.season.value,
        origin.episode.episode.toString(),
        source.thread.value,
        source.item.seq.toString(),
        origin.operation.toString(),
        origin.contentHash,
        asset.id,
        asset.hash.orEmpty(),
        page.toString(),
    )
}
