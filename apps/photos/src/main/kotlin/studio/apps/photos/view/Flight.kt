package studio.apps.photos.view

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionSpec
import studio.ui.phone.media.ImagePoint
import studio.ui.phone.media.PhotoBounds
import studio.ui.phone.media.ZoomGeometry
import studio.ui.phone.media.ZoomState

private const val OPEN = 1f
private const val CLOSED = 0f
private const val HALF = 0.5f
private const val SIDES = 2

/** A picture comes out of its tile and goes back into it. Without a tile, or with reduced motion, it only appears. */
@Stable
internal class Flight(
    private val motion: MotionSpec,
    private val tile: () -> PhotoBounds?,
) {
    /** Without movement the picture is simply there, from the first frame on. */
    private val way = Animatable(if (motion.fade) OPEN else CLOSED)
    var leaving by mutableStateOf(false)
        private set

    /** The upper left corner of the page in the window. Tiles are measured in the window. */
    var area by mutableStateOf(ImagePoint.Origin)

    /** The picture in front. While a finger drags it away, the page under it comes through. */
    var front by mutableStateOf<ZoomState?>(null)

    /** From nothing to one. It is read while drawing, so that no page is composed again on the way. */
    val progress: Float get() = way.value
    val cover: Float get() = progress * (front?.layer?.opacity ?: OPEN)

    fun leave() {
        leaving = true
    }

    /** The place in the tile where [content] is drawn, or null while there is nothing to fly from. */
    fun from(
        content: ImagePoint,
        inset: Float,
    ): PhotoBounds? {
        if (motion.fade || progress == OPEN) return null
        val print = tile()?.print(content, inset) ?: return null
        return print.copy(left = print.left - area.x, top = print.top - area.y)
    }

    suspend fun go(gone: () -> Unit) {
        val end = if (leaving) CLOSED else OPEN
        if (motion.fade) way.snapTo(end) else way.animateTo(end, motion.spec)
        if (leaving) gone()
    }
}

/** A tile shows the whole picture inside a margin. That print is what grows, not the paper around it. */
internal fun PhotoBounds.print(
    content: ImagePoint,
    inset: Float,
): PhotoBounds {
    val size = ZoomGeometry(content, ImagePoint(width - inset * SIDES, height - inset * SIDES)).fitted
    return PhotoBounds(left + (width - size.x) * HALF, top + (height - size.y) * HALF, size.x, size.y)
}

@Composable
internal fun rememberFlight(
    tile: () -> PhotoBounds?,
    gone: () -> Unit,
): Flight {
    val motion = Studio.motion.sendFly
    val current by rememberUpdatedState(tile)
    val end by rememberUpdatedState(gone)
    val flight = remember(motion) { Flight(motion) { current() } }
    LaunchedEffect(flight, flight.leaving) { flight.go { end() } }
    return flight
}
