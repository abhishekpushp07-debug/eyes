package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import studio.apps.chat.list.Receipt

/** A screen-space rectangle shared by the opening and closing transitions. */
internal data class PhotoBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    fun towards(
        end: PhotoBounds,
        progress: Float,
    ): PhotoBounds {
        val fraction = if (progress.isFinite()) progress.coerceIn(START, END) else START
        if (fraction == START) return this
        if (fraction == END) return end

        fun interpolate(
            from: Float,
            to: Float,
        ) = from + (to - from) * fraction

        return PhotoBounds(
            interpolate(left, end.left),
            interpolate(top, end.top),
            interpolate(width, end.width),
            interpolate(height, end.height),
        )
    }

    private companion object {
        const val START = 0f
        const val END = 1f
    }
}

/** Where a picture lies on the glass. It is asked for when the picture flies out, and again when it flies back. */
@Stable
internal class PhotoPlace(
    private val fixed: PhotoBounds? = null,
) {
    var coordinates by mutableStateOf<LayoutCoordinates?>(null)

    /** The picture is in the viewer, and nobody sees it twice. */
    var away by mutableStateOf(false)

    val bounds: PhotoBounds?
        get() {
            val rect = coordinates?.takeIf { it.isAttached }?.boundsInWindow() ?: return fixed
            return PhotoBounds(rect.left, rect.top, rect.width, rect.height)
        }
}

/** The picture that lies here is gone as long as the viewer has it. */
internal fun Modifier.pictureAt(place: PhotoPlace): Modifier =
    onPlaced { place.coordinates = it }.graphicsLayer { alpha = if (place.away) GONE else HERE }

private const val HERE = 1f
private const val GONE = 0f

@Immutable
internal data class PhotoBubble(
    val time: String,
    val outgoing: Boolean,
    val caption: String? = null,
    val forwarded: Boolean = false,
    val receipt: Receipt? = null,
)
