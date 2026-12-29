package studio.surfaces.compare

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.json.JsonObject

/** The drawing board of development needs Android's canvas: here a picture has no places. */
internal class Place(val id: String, val label: String) {
    val center = ImagePoint(0f, 0f)

    @Suppress("UNUSED_PARAMETER")
    fun contains(point: ImagePoint): Boolean = false
}

@Suppress("UnusedReceiverParameter")
internal fun JsonObject.places(): List<Place> = emptyList()

@Suppress("UNUSED_PARAMETER")
internal fun reviewImage(name: String, outlines: List<Place>): ImageBitmap = ImageBitmap(1, 1)
