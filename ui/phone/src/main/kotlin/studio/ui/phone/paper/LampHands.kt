package studio.ui.phone.paper

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.Velocity
import studio.ui.phone.media.ZoomState

/** One finger is the lamp's and two are the sheet's. A tap is nobody's here: it belongs to what stands up out of the paper. */
internal fun Modifier.lampHands(
    lamp: LampState,
    zoom: ZoomState,
    release: () -> Unit,
): Modifier =
    pointerInput(lamp, zoom) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val hands = LampHands(lamp, zoom, size.width * REACH, viewConfiguration.touchSlop)
            try {
                do {
                    val event = awaitPointerEvent()
                    if (hands.move(event)) event.changes.forEach { if (it.positionChanged()) it.consume() }
                } while (event.changes.any { it.pressed })
            } finally {
                if (hands.lit) release()
                zoom.finish(zoom.settle(Velocity.Zero))
            }
        }
    }

/** One gesture, from the first finger down to the last one up. */
private class LampHands(
    private val lamp: LampState,
    private val zoom: ZoomState,
    private val reach: Float,
    private val slop: Float,
) {
    var lit = false
        private set
    private var pinched = false
    private var way = Offset.Zero

    /** Whether the movement was used here. */
    fun move(event: PointerEvent): Boolean {
        pinched = pinched || event.changes.count { it.pressed } > ONE
        if (pinched) pinch(event) else drag(event.calculatePan())
        return pinched || lit
    }

    private fun drag(pan: Offset) {
        way += pan
        if (!lit && way.getDistance() > slop) {
            lit = true
            lamp.press()
        }
        if (lit) lamp.drag(pan / reach)
    }

    private fun pinch(event: PointerEvent) {
        val larger = event.calculateZoom()
        // A whole sheet has nowhere to go. The viewer of pictures would throw it away here.
        if (larger == WHOLE && zoom.layer.scale == WHOLE) return
        zoom.onGesture(event.calculateCentroid(useCurrent = false), event.calculatePan(), larger)
    }

    private companion object {
        const val ONE = 1
        const val WHOLE = 1f
    }
}

/** From overhead to the rim, in parts of the width: a thumb's way, so that no light needs a second stroke. */
private const val REACH = 0.4f
