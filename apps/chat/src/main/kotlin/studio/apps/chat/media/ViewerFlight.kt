package studio.apps.chat.media

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import studio.ui.kit.Studio

private const val OPEN = 1f
private const val CLOSED = 0f
private const val HALF = 0.5f

/** The way of a picture from its message into the viewer and back. */
@Stable
internal class ViewerFlight(
    private val find: () -> PhotoPlace?,
) {
    private var place = find()
    private val opening = Animatable(if (place == null) OPEN else CLOSED)
    private var settled by mutableStateOf(place == null)
    var closing by mutableStateOf(false)
        private set

    /** The message may have moved while its picture was open, and in an album another picture may leave. */
    var origin by mutableStateOf(place?.bounds)
        private set
    val part: Float get() = opening.value
    val still: Boolean get() = settled && !closing

    fun leave() {
        away(false)
        place = find()
        away(true)
        origin = place?.bounds
        closing = true
    }

    fun away(gone: Boolean) {
        place?.away = gone
    }

    suspend fun run(spec: FiniteAnimationSpec<Float>) {
        opening.animateTo(if (closing) CLOSED else OPEN, spec)
        settled = !closing
        if (closing) away(false)
    }
}

/** A new window size replaces zoom geometry, not the picture that is opening or closing. */
@Composable
internal fun rememberFlight(
    opened: Any,
    place: () -> PhotoPlace?,
    close: () -> Unit,
): ViewerFlight {
    val transition = Studio.motion.sendFly
    val flight = remember(opened) { ViewerFlight(if (transition.fade) ({ null }) else place) }
    val end = rememberUpdatedState(close)
    DisposableEffect(flight) {
        flight.away(true)
        onDispose { flight.away(false) }
    }
    LaunchedEffect(flight, flight.closing, transition) {
        flight.run(transition.spec)
        if (flight.closing) end.value()
    }
    return flight
}

/** The picture grows out of its place and shrinks back into it. A tile shows the middle of a picture, never a squeezed one. */
internal fun GraphicsLayerScope.viewerTransform(
    geometry: ZoomGeometry,
    layer: ViewerLayer,
    origin: PhotoBounds?,
    progress: Float,
) {
    val fitted = geometry.fitted
    if (origin == null || fitted.x <= CLOSED || fitted.y <= CLOSED) {
        translationX = layer.offset.x
        translationY = layer.offset.y
        scaleX = layer.scale
        scaleY = layer.scale
        alpha = progress
        return
    }
    val rest = OPEN - progress
    val cover = maxOf(origin.width / fitted.x, origin.height / fitted.y)
    val zoom = cover * rest + layer.scale * progress
    translationX = (origin.left + origin.width * HALF - geometry.center.x) * rest + layer.offset.x * progress
    translationY = (origin.top + origin.height * HALF - geometry.center.y) * rest + layer.offset.y * progress
    scaleX = zoom
    scaleY = zoom
    alpha = OPEN
    clip = progress < OPEN
    if (clip) shape = FlightWindow(Size(origin.width / cover, origin.height / cover), progress)
}

/** The part of the picture that is seen on its way, from the cut of the tile to the whole. */
private class FlightWindow(
    private val tile: Size,
    private val part: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val seen = lerp(tile, size, part)
        return Outline.Rectangle(Rect(size.center - seen.center, seen))
    }
}
