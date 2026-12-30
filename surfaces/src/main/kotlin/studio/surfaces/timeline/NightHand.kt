package studio.surfaces.timeline

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.Density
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
        val hand = NightHand(view, desk, glide, viewConfiguration.touchSlop.toDouble() / density)
        val start = spot(down)
        // Whoever takes the touch away, or closes the tool under it, leaves no finger behind.
        try {
            hand.down(start, tapped?.isTwice(start) == true)
            tapped = follow(hand)?.let { speed -> start.takeIf { hand.up(speed) } }
        } finally {
            hand.leave()
        }
    }
}

/** Goes with the fingers until the last one is lifted, and gives its speed in dp a second. Null when it was taken away. */
private suspend fun AwaitPointerEventScope.follow(hand: NightHand): Double? {
    val speed = VelocityTracker()
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.any(PointerInputChange::isConsumed)) return null
        val fingers = event.changes.filter(PointerInputChange::pressed)
        if (fingers.isEmpty()) return speed.calculateVelocity().y.toDouble() / density
        if (fingers.size > ONE) {
            hand.spread(spread(event))
        } else {
            speed.addPointerInputChange(fingers.first())
            hand.move(spot(fingers.first()))
        }
        event.changes.forEach(PointerInputChange::consume)
    }
}

private fun Density.spot(change: PointerInputChange) =
    Spot(
        change.position.x.toDouble() / density,
        change.position.y.toDouble() / density,
        change.uptimeMillis.toDouble(),
    )

private fun Density.spread(event: PointerEvent): Spreading {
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

    /** The other hand may turn a clock while this finger lies there. */
    private val plan = view.plan
    private val finger = NightFinger(slop, view.axis?.moves == true) { x, y -> view.under(x, y, desk) }
    private var lifted = false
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
        finger.mark?.let(::show)
    }

    /** Without a [mark] it is as before the finger came. */
    private fun show(mark: SilenceMark?) {
        val quiet = mark?.quiet?.let { if (view.plan === plan) it else view.plan.again(it) }
        if (quiet ==
            null
        ) {
            view.marks.restore(before)
        } else {
            view.marks.open(if (quiet === mark.quiet) mark else mark.now(quiet))
        }
        view.keep(plan)
    }

    fun move(spot: Spot) {
        if (!many) {
            finger.move(spot)
            show(finger.mark)
        }
        if (many || finger.does == Does.SCROLLS) view.axis?.let { view.look(it.pan(spot.y - last)) }
        last = spot.y
    }

    fun spread(way: Spreading) {
        many = true
        show(null)
        view.axis?.let { view.look(it.spread(way.from, way.to, way.factor)) }
        last = way.to
    }

    /** [speed] is in dp a second. True when this was a tap that a second one can follow. */
    fun up(speed: Double): Boolean {
        lifted = true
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

    /** Always the last call. A touch that was taken away has done nothing. */
    fun leave() {
        if (!lifted) show(null)
        view.marks.pressed = false
    }

    private fun tap() {
        val lane = finger.mark?.lane
        if (lane == null) {
            view.marks.touch(finger.up())
            view.keep(plan)
        }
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
