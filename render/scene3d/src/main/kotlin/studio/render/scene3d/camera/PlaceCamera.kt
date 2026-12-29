package studio.render.scene3d.camera

import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

private const val HALF = 0.5
private const val WHOLE = 1.0
private const val HALF_TURN = 180.0
private const val TURN = 360.0
private const val AT_REST = 0.0

/**
 * The eye of a place. It hangs behind a pivot that never leaves the place, so every picture shows some of it, also on the
 * way from one view to the next. Lengths are metres, angles degrees.
 *
 * The feet ([stance]) and the head ([gaze]) glide apart from each other. A finger takes the head at any time. A step that
 * has begun is finished, because a stop in mid air would leave the player between two places.
 */
internal class PlaceCamera(
    private val place: PlaceScene,
) {
    private val frames = PlaceFrames(place)
    private val stance = Glide(Feet.COUNT)
    private val gaze = Glide(GAZE)
    private val aim = DoubleArray(Feet.COUNT)
    private val look = DoubleArray(GAZE)
    private val output = CameraOutput()
    private var width = STILL_WIDTH
    private var height = STILL_HEIGHT
    private var closeness = WHOLE
    private var pinched = WHOLE
    private val aspect get() = width / height

    /** Reduced motion, and everything before the first frame. */
    var cuts = false

    /** Where a pinch may step to: not onto a level that is lifted off. */
    var stands: List<PlaceStand> = place.stands

    var view: PlaceView = PlaceView.Outside
        private set
    val moving: Boolean get() = stance.moving || gaze.moving

    init {
        gaze.cut(HOME.into(look))
        stance.cut(aimed())
    }

    /** A new size of the picture cuts: nobody follows a movement while the phone turns. */
    fun picture(
        width: Double,
        height: Double,
    ) {
        if (minOf(width, height) <= AT_REST || (width == this.width && height == this.height)) return
        this.width = width
        this.height = height
        stance.cut(aimed())
    }

    fun go(
        next: PlaceView,
        asked: PlaceLook? = null,
    ) {
        val home = homeOf(next) ?: return
        view = next
        closeness = WHOLE
        pinched = WHOLE
        val own = asked?.takeIf { next !is PlaceView.Above && it.heading.isFinite() && it.tilt.isFinite() }
        (own ?: home).into(look)
        look[TILT] = look[TILT].coerceIn(tilts())
        look[HEADING] = gaze.now[HEADING] + wrap(look[HEADING] - gaze.now[HEADING])
        aimed()
        if (cuts) {
            gaze.cut(look)
            stance.cut(aim)
        } else {
            gaze.start(look, STEP_SECONDS)
            stance.start(aim, STEP_SECONDS)
        }
    }

    fun reset() = go(view)

    /** Inside the wall stays under the finger. Outside the near side of the model does, half a turn for one width. */
    fun turn(
        dx: Double,
        dy: Double,
    ) {
        if (view is PlaceView.Above || !dx.isFinite() || !dy.isFinite()) return
        pinched = WHOLE
        if (!stance.moving) gaze.stop()
        gaze.push(HEADING, dx * headingPerPixel(), anywhere)
        gaze.push(TILT, dy * tiltPerPixel(), tilts())
    }

    /** Speeds in degrees per second, where one width is half a turn, as the gestures measure them. */
    fun release(
        yawSpeed: Double,
        pitchSpeed: Double,
    ) {
        val speed = hypot(yawSpeed, pitchSpeed)
        if (cuts || view is PlaceView.Above || stance.moving || !speed.isFinite() || speed < SLOWEST) return
        // A third of the time at full speed is what a landing over the whole time covers.
        val pixels = minOf(WHOLE, FASTEST / speed) * width / HALF_TURN * FLICK_SECONDS / LANDING
        look[HEADING] = gaze.now[HEADING] + yawSpeed * pixels * headingPerPixel()
        look[TILT] = (gaze.now[TILT] + pitchSpeed * pixels * tiltPerPixel()).coerceIn(tilts())
        gaze.start(look, FLICK_SECONDS, thrown = true)
    }

    /** Below one is closer. Outside the model grows until the player steps in; elsewhere a short pinch is a step. */
    fun zoom(factor: Double) {
        if (!factor.isFinite() || factor <= AT_REST || stance.moving) return
        gaze.stop()
        if (view == PlaceView.Outside) grow(factor) else step(factor)
    }

    private fun grow(factor: Double) {
        val next = closeness * factor
        closeness = next.coerceIn(STEP_IN, WHOLE)
        if (next >= STEP_IN || !stepIn()) stance.cut(aimed())
    }

    private fun step(factor: Double) {
        pinched = if (view is PlaceView.Inside) maxOf(WHOLE, pinched * factor) else pinched * factor
        if (pinched > STEP_OUT) go(PlaceView.Outside)
        if (pinched < WHOLE / STEP_OUT) stepIn()
    }

    /** The hand says closer to what I look at, not turn me round: only a chosen stand looks the way of its still. */
    private fun stepIn(): Boolean {
        val into = inTheMiddle() ?: return false
        go(PlaceView.Inside(into.id), PlaceLook(gaze.now[HEADING]))
        return true
    }

    /** Return whether another frame is needed. */
    fun advance(seconds: Double): Boolean {
        if (!seconds.isFinite() || seconds <= AT_REST) return moving
        val feet = stance.advance(seconds)
        return gaze.advance(seconds) || feet
    }

    fun sight(): PlaceSight {
        val look = PlaceLook(gaze.now[HEADING].mod(TURN), gaze.now[TILT])
        val feet = stance.now
        val angle = feet[Feet.ANGLE]
        val pivot = ScenePoint(feet[Feet.X], feet[Feet.Y], feet[Feet.Z])
        val ahead = look.ahead
        val behind = feet[Feet.SPAN] / slope(angle)
        // Who steps out while he looks up would go down through the floor.
        val room = if (ahead.y > AT_REST) maxOf(AT_REST, pivot.y - frames.floor - LOWEST_EYE) / ahead.y else behind
        return PlaceSight(pivot - ahead * minOf(behind, room), look, angle, aspect, feet[Feet.HORIZON])
    }

    fun view(sight: PlaceSight): CameraOutput {
        val target = sight.eye + sight.look.ahead
        val away = sight.eye - frames.middle
        val distance = sqrt(away dot away)
        sight.eye.into(output.eye)
        target.into(output.target)
        sight.look.up.into(output.up)
        output.near = maxOf(NEAREST, distance - frames.radius * PADDING)
        output.far = distance + frames.radius * PADDING
        output.angle = sight.angle
        output.horizon = sight.horizon
        return output
    }

    private fun tilts(): ClosedFloatingPointRange<Double> =
        when (view) {
            is PlaceView.Inside -> -HEAD_TILT..HEAD_TILT
            is PlaceView.Above -> DOWN.tilt..DOWN.tilt
            PlaceView.Outside -> STEEPEST..FLATTEST
        }

    private fun headingPerPixel(): Double =
        if (view is PlaceView.Inside) {
            -opening(slope(frames.insideAngle(aspect)) * aspect) / width
        } else {
            HALF_TURN / width
        }

    private fun tiltPerPixel(): Double =
        if (view is PlaceView.Inside) {
            frames.insideHeight(aspect) / height
        } else {
            -HALF_TURN /
                width
        }

    /** Null for a name that the place does not have. Who steps out keeps looking the same way. */
    private fun homeOf(next: PlaceView): PlaceLook? =
        when (next) {
            is PlaceView.Inside -> frames.stand(next)?.still?.look
            is PlaceView.Above -> DOWN.takeIf { frames.level(next) != null }
            PlaceView.Outside -> if (view is PlaceView.Inside) HOME.copy(heading = gaze.now[HEADING]) else HOME
        }

    /** The nearest stand in the middle third of the picture, or the one that is closest to the middle. */
    private fun inTheMiddle(): PlaceStand? {
        val sight = sight()
        val aside =
            stands.associateWith { stand ->
                sight.project(stand.eye)?.let { maxOf(abs(it.x - HALF), abs(it.y - HALF)) } ?: Double.MAX_VALUE
            }
        return aside.filterValues { it < MIDDLE }.keys.minByOrNull { (it.eye - sight.eye).run { this dot this } }
            ?: aside.minByOrNull { it.value }?.key
    }

    private fun aimed(): DoubleArray = frames.aim(view, aspect, closeness, aim)

    private fun PlaceLook.into(target: DoubleArray): DoubleArray {
        target[HEADING] = heading
        target[TILT] = tilt
        return target
    }

    private fun wrap(angle: Double): Double = (angle + HALF_TURN).mod(TURN) - HALF_TURN

    private companion object {
        const val HEADING = 0
        const val TILT = 1
        const val GAZE = 2
        const val STILL_WIDTH = 3.0
        const val STILL_HEIGHT = 4.0
        const val LOWEST_EYE = 0.1
        const val NEAREST = 0.05
        const val PADDING = 1.01
        const val STEP_SECONDS = 0.45
        const val FLICK_SECONDS = 0.5
        const val LANDING = 3.0
        const val SLOWEST = 10.0
        const val FASTEST = 360.0
        const val STEP_IN = 0.6
        const val STEP_OUT = 1.15
        const val MIDDLE = 1.0 / 6.0
        const val HEAD_TILT = 50.0
        const val STEEPEST = -80.0
        const val FLATTEST = -12.0
        val anywhere = Double.NEGATIVE_INFINITY..Double.POSITIVE_INFINITY
        const val HOME_HEADING = 30.0
        const val HOME_TILT = -35.0
        const val STRAIGHT_DOWN = -90.0
        val HOME = PlaceLook(HOME_HEADING, HOME_TILT)
        val DOWN = PlaceLook(AT_REST, STRAIGHT_DOWN)
    }
}
