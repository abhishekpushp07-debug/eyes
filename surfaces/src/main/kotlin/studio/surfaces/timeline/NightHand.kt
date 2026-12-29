package studio.surfaces.timeline

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import studio.surfaces.timeline.NightFinger.Does
import studio.surfaces.timeline.NightFinger.Spot
import kotlin.math.abs

/** One finger marks, holds or scrolls. Two bring the night closer. Two quick taps are one step closer. */
internal suspend fun PointerInputScope.nightHand(
    view: NightView,
    desk: NightDesk,
    glide: NightGlide,
) {
    var tapped: Spot? = null
    awaitEachGesture {
        val down = awaitFirstDown()
        val speed = VelocityTracker()
        val hand = NightHand(view, desk, glide, viewConfiguration.touchSlop.toDouble() / density)
        val start = spot(down)
        hand.down(start, tapped?.isTwice(start) == true)
        do {
            val event = awaitPointerEvent()
            val fingers = event.changes.filter(PointerInputChange::pressed)
            if (fingers.size > ONE) {
                hand.spread(spread(event))
            } else if (fingers.size == ONE) {
                speed.addPointerInputChange(fingers.first())
                hand.move(spot(fingers.first()))
            }
            event.changes.forEach(PointerInputChange::consume)
        } while (fingers.isNotEmpty())
        tapped = start.takeIf { hand.up(speed.calculateVelocity().y.toDouble() / density) }
    }
}

private fun PointerInputScope.spot(change: PointerInputChange) =
    Spot(
        change.position.x.toDouble() / density,
        change.position.y.toDouble() / density,
        change.uptimeMillis.toDouble(),
    )

private fun PointerInputScope.spread(event: PointerEvent): Spreading {
    val from = event.calculateCentroid(useCurrent = false).y
    return Spreading(
        from.toDouble() / density,
        (from + event.calculatePan().y).toDouble() / density,
        event.calculateZoom().toDouble(),
    )
}

private fun Spot.isTwice(next: Spot): Boolean =
    next.millis - millis < TWICE && abs(next.x - x) < FINGER && abs(next.y - y) < FINGER

/** Two fingers went from the height [from] to the height [to] and [factor] apart. */
internal class Spreading(
    val from: Double,
    val to: Double,
    val factor: Double,
)

/** The fingers from the first touch until the last one is lifted. Everything in dp. */
internal class NightHand(
    private val view: NightView,
    desk: NightDesk,
    private val glide: NightGlide,
    slop: Double,
) {
    private val before = view.marks.held()
    private val finger = NightFinger(slop) { x, y -> view.under(x, y, desk) }
    private var many = false
    private var again = false
    private var last = NOWHERE

    fun down(
        spot: Spot,
        twice: Boolean,
    ) {
        glide.stop()
        again = twice
        last = spot.y
        finger.down(spot)
        view.marks.pressed = true
        finger.mark?.let(view.marks::open)
    }

    fun move(spot: Spot) {
        if (!many) finger.move(spot)
        val mark = finger.mark
        if (many || finger.does == Does.SCROLLS) {
            view.marks.restore(before)
            view.axis?.let { view.look(it.pan(spot.y - last)) }
        } else if (mark != null) {
            view.marks.open(mark)
        }
        last = spot.y
    }

    fun spread(way: Spreading) {
        many = true
        view.marks.restore(before)
        view.axis?.let { view.look(it.spread(way.from, way.to, way.factor)) }
        last = way.to
    }

    /** [speed] is in dp a second. True when this was a tap that a second one can follow. */
    fun up(speed: Double): Boolean {
        view.marks.pressed = false
        val axis = view.axis ?: return false
        when {
            many -> glide.to(axis.settled())
            finger.does == Does.SCROLLS -> glide.fling(speed)
            finger.does == Does.MARKS -> Unit
            again -> glide.to(axis.step(last, nearer = true))
            else -> tap()
        }
        return !many && !again && finger.does == Does.WAITS
    }

    private fun tap() {
        val lane = finger.mark?.lane
        if (lane == null) view.marks.touch(finger.up())
        (
            lane ?: view.marks.holding.things
                .lastOrNull()
                ?.fact
                ?.lane
        )?.let(view::use)
    }
}

private const val ONE = 1
private const val TWICE = 300.0
private const val NOWHERE = 0.0
