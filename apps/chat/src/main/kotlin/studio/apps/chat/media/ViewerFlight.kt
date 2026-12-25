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
import studio.ui.kit.Studio

private const val OPEN = 1f
private const val CLOSED = 0f

/** The way of a picture from its message into the viewer and back. */
@Stable
internal class ViewerFlight(
    private val place: PhotoPlace?,
) {
    private val opening = Animatable(if (place == null) OPEN else CLOSED)
    private var settled by mutableStateOf(false)
    var closing by mutableStateOf(false)
        private set

    /** The message may have moved while its picture was open. */
    var origin by mutableStateOf(place?.bounds)
        private set
    val part: Float get() = opening.value
    val still: Boolean get() = settled && !closing

    fun leave() {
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
    details: ViewerDetails,
    close: () -> Unit,
): ViewerFlight {
    val transition = Studio.motion.sendFly
    val flight = remember(details) { ViewerFlight(details.origin.takeUnless { transition.fade }) }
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
