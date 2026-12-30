package studio.apps.chat.media

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import studio.apps.chat.chatPlayback
import studio.engine.director.DirectorMode
import studio.engine.query.InteractionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.ui.phone.media.displaySize
import studio.ui.phone.plugin.AppPluginHost

@Composable
internal fun AppPluginHost.singlePicture(
    photos: SessionPhotos,
    page: OpenedPage,
    window: IntSize,
    controls: AlbumActions,
) {
    val target = page.target
    val item = target.item as? Item.Bubble ?: return
    val asset = photos.pages(target.thread, item).singleOrNull() ?: return
    val zoom = remember(asset, window) { ZoomState(asset.displaySize(), window) }
    val details = pictureDetails(page, item, asset)
    val actions =
        ViewerActions(
            controls.close,
            save = { controls.save(target) },
            onRegionTap = regionListener(photos, target),
            readInfo = { readPicture(target.thread, item, target.page) },
            sheet = askedSheet(asset),
        )
    key(target.thread, target.item, target.page) {
        photoViewer(zoom, details, actions) {
            item.albumKind().photoContent { photos.fullImage(target, window, Modifier.fillMaxSize()) }
        }
    }
}

/** Only a revealed, active picture accepts taps. Its choices include all labelled regions. */
@Composable
internal fun AppPluginHost.regionListener(
    photos: SessionPhotos,
    page: PhotoPage,
): ((String) -> Unit)? {
    val owner = chatPlayback() ?: return null
    val state =
        owner.session.state
            .collectAsState()
            .value
    val interaction = state.offeredRegions(photos, page) ?: return null
    val listener =
        remember(this, owner, photos, page, interaction) {
            RegionListener(this, photos, page, interaction)
        }
    DisposableEffect(listener) { onDispose { listener.close() } }
    return listener
}

private fun SessionState.offeredRegions(
    photos: SessionPhotos,
    page: PhotoPage,
): InteractionView? {
    if (!allowsMedia() || director.mode == DirectorMode.ENDED) return null
    if (director.focus != OpContext.InThread(page.thread)) return null
    val asset = photos.pages(page.thread, page.item).getOrNull(page.page) ?: return null
    if (asset.picture?.regions.isNullOrEmpty()) return null
    return interaction?.takeIf { action ->
        action.actTargets.any { it is Target.Hotspot && it.asset.value == asset.id }
    }
}

private class RegionListener(
    private val host: AppPluginHost,
    private val photos: SessionPhotos,
    private val page: PhotoPage,
    private val interaction: InteractionView,
) : (String) -> Unit {
    private var open = true

    fun close() {
        open = false
    }

    override fun invoke(region: String) {
        if (!open) return
        val state =
            host
                .chatPlayback()
                ?.session
                ?.state
                ?.value ?: return
        if (state.offeredRegions(photos, page) != interaction) return
        val asset = photos.pages(page.thread, page.item).getOrNull(page.page) ?: return
        if (asset.picture?.regions?.none { it.id == region } != false) return
        val target = Target.Hotspot(AssetId(asset.id), region)
        if (target in interaction.actTargets) host.intent(Intent.Play(Input.Act(target)))
    }
}
