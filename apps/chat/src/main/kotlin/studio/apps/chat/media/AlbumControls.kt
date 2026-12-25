package studio.apps.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import studio.engine.world.Item
import studio.ui.kit.layout.safeBottom
import studio.ui.phone.plugin.AppPluginHost

@Immutable
internal class AlbumActions(
    val close: () -> Unit,
    val save: (PhotoPage) -> Unit,
    val saving: Saving = Saving.OPEN,
)

/** An action belongs to the settled picture. A retained tap cannot act on a later swipe. */
@Composable
internal fun albumControls(
    host: AppPluginHost,
    photos: SessionPhotos,
    initial: PhotoPage,
    pager: PagerState,
    actions: AlbumActions,
) {
    if (pager.isScrollInProgress) return
    val index = pager.settledPage
    val thread = initial.thread
    val item = initial.item as? Item.Bubble ?: return
    val asset = photos.pages(thread, item).getOrNull(index) ?: return
    key(ArtworkKey(photos.episode, thread, item), index) {
        val page = PhotoPage(thread, item, index)
        val details = host.pictureDetails(OpenedPage(page), item, asset)
        var info by remember { mutableStateOf(false) }
        val active = { !pager.isScrollInProgress && pager.settledPage == index }
        Box(Modifier.fillMaxSize()) {
            viewerToolbar(details, actions.close, actions.saving, { if (active()) actions.save(page) }) {
                if (active()) {
                    info = !info
                    if (info) host.readPicture(thread, item, index)
                }
            }
            if (info) {
                val inset = MediaTokens.inset
                val panel =
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black)
                        .safeBottom()
                        .padding(inset, inset, inset, inset + MediaTokens.gap + inset)
                mediaText(details.info, panel, color = Color.White)
            }
        }
    }
}
