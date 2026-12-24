package studio.apps.chat.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import studio.apps.chat.timeline.PixelSize
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.script.model.ir.Body

/** A single revealed photo. Albums retain their own tile layout and explicit page indices. */
@Immutable
internal class PlaceholderPhoto private constructor(
    val reservation: MediaReservation,
    private val art: PackArtwork,
) {
    @Composable
    fun draw() = art.draw()

    companion object {
        private const val FIRST = 0

        fun resolve(
            artwork: RevealedArtwork,
            event: Emit.ItemAdded,
            listWidth: Int,
            density: Float,
        ): PlaceholderPhoto? {
            val photo = artwork.resolve(event, FIRST) ?: return null
            val media = (event.item as? Item.Bubble)?.body as? Body.Media ?: return null
            if (media.rendererKey() != "photo") return null
            val dimensions = PixelSize(photo.card.widthPx, photo.card.heightPx)
            return PlaceholderPhoto(MediaReservation(media, listWidth, density, dimensions), photo)
        }
    }
}
