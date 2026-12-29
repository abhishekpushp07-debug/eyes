package studio.app.book3

import androidx.compose.runtime.Composable
import studio.app.PlaceholderApp
import studio.apps.photos.GalleryMedia
import studio.apps.photos.photosApp
import studio.script.model.pack.TitlePack
import studio.surfaces.unlock.unlockSurface
import studio.ui.kit.icons.Icons
import studio.ui.phone.examine.examinedPhone

/** Phase 58: pictures and a phone under examination. */
internal object P58Wiring : PhaseWiring {
    override fun apps(at: PlayingTitle) =
        listOf(photosApp(at.owner, at.title, GalleryMedia(at.pack, at.images, P54Wiring.slot(at)), at.tools.background))

    override fun tools(at: PlayingTitle) = listOf(unlockSurface(at.owner, at.title, at.images))

    override fun catalog(title: TitlePack?) = listOf(PlaceholderApp("photos", "Photos") { Icons.Image })

    @Composable
    override fun Around(
        at: PlayingTitle,
        content: @Composable () -> Unit,
    ) = examinedPhone(at.owner, at.title, content)

    private val PlayingTitle.images
        get() =
            tools.media
                ?.images
                ?.forTitle(title)
                ?.images
}
