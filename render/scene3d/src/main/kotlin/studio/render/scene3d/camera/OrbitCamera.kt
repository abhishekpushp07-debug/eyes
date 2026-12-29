package studio.render.scene3d.camera

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

private const val ORIGIN = 0.0
private const val UNIT = 1.0
private const val STATIONARY = 0.0
private const val START_TIME = 0.0
private const val POLE = 90.0
private const val HALF_TURN = 180.0
private const val TURN = 360.0
private const val LOW_PITCH = -10.0
private const val HIGH_PITCH = 80.0
private const val OBJECT_ANGLE = 45.0
private const val MIDDLE = 0.5
private const val AXES = 3
private const val X = 0
private const val Y = 1
private const val Z = 2

internal data class Sphere(
    val x: Double,
    val y: Double,
    val z: Double,
    val radius: Double,
) {
    init {
        require(x.isFinite() && y.isFinite() && z.isFinite() && radius.isFinite() && radius > ORIGIN)
    }
}

internal data class CameraLimits(
    val nearest: Double,
    val farthest: Double,
    val bottom: Double = LOW_PITCH,
    val top: Double = HIGH_PITCH,
) {
    init {
        require(nearest > ORIGIN && nearest <= farthest && farthest.isFinite())
        require(bottom > -POLE && top < POLE && bottom <= top)
    }
}

/** Reused output for the look-at and projection calls on the render thread. The angle opens from bottom to top. */
internal class CameraOutput {
    val eye = DoubleArray(AXES)
    val target = DoubleArray(AXES)
    val up = DoubleArray(AXES)
    var near = ORIGIN
    var far = ORIGIN
    var angle = OBJECT_ANGLE
    var horizon = MIDDLE
    private val height get() = near * tan(Math.toRadians(angle * MIDDLE)) / MIDDLE

    /** The edges of the picture on the near plane. Eye level lies at [horizon] of the height, from the top. */
    val top get() = height * horizon
    val bottom get() = height * (horizon - UNIT)

    fun right(aspect: Double) = height * aspect * MIDDLE
}

/**
 * Angles are degrees. All lengths use the same model-space units as the sphere.
 * The host supplies the critically damped settle spring's angular frequency.
 */
internal class OrbitCamera(
    private val limits: CameraLimits,
    private val openingYaw: Double,
    private val openingPitch: Double,
    private val openingDistance: Double,
    private val settleFrequency: Double,
) {
    private var sphere = Sphere(ORIGIN, ORIGIN, ORIGIN, UNIT)
    private var homeDistance = openingDistance
    private var yawSpeed = STATIONARY
    private var pitchSpeed = STATIONARY
    private var panRight = ORIGIN
    private var panUp = ORIGIN
    private var resetTime = START_TIME
    private var spring: Spring? = null
    private val output = CameraOutput()

    private data class Spring(
        val yaw: Double,
        val pitch: Double,
        val distance: Double,
        val right: Double,
        val up: Double,
    )

    var yaw = openingYaw
        private set
    var pitch = openingPitch
        private set
    var distance = openingDistance
        private set
    val moving: Boolean get() = spring != null || yawSpeed != STATIONARY || pitchSpeed != STATIONARY

    init {
        require(openingYaw.isFinite() && openingPitch in limits.bottom..limits.top)
        require(openingDistance in limits.nearest..limits.farthest)
        require(settleFrequency.isFinite() && settleFrequency > ORIGIN)
    }

    /** Use the authored distance for a still-to-model match, including after a previous auto-frame. */
    fun place(bounds: Sphere) {
        sphere = bounds
        homeDistance = openingDistance
        reset(animated = false)
    }

    fun frame(
        bounds: Sphere,
        verticalFov: Double,
        aspect: Double,
    ) {
        if (!aspect.isFinite() || aspect <= ORIGIN || verticalFov <= ORIGIN || verticalFov >= HALF_TURN ||
            !verticalFov.isFinite()
        ) {
            return
        }
        val shortTangent = tan(verticalFov * PI / TURN) * minOf(UNIT, aspect)
        // A perspective sphere is bounded by tangent rays.
        val ideal = bounds.radius * hypot(UNIT, UNIT / (FILL * shortTangent))
        sphere = bounds
        homeDistance = ideal.coerceIn(limits.nearest, limits.farthest)
        reset(animated = false)
    }

    fun orbit(
        dx: Double,
        dy: Double,
        width: Double,
    ) {
        if (width <= ORIGIN || !width.isFinite() || !dx.isFinite() || !dy.isFinite()) return
        val horizontal = dx / width * HALF_TURN
        val vertical = dy / width * HALF_TURN
        if (!horizontal.isFinite() || !vertical.isFinite()) return
        stop()
        rotate(horizontal, vertical)
    }

    fun zoom(factor: Double) {
        if (!factor.isFinite() || factor <= ORIGIN) return
        stop()
        distance = (distance * factor).coerceIn(limits.nearest, limits.farthest)
    }

    fun pan(
        right: Double,
        up: Double,
    ) {
        if (!right.isFinite() || !up.isFinite()) return
        stop()
        val extent = sphere.radius
        panRight = (panRight + right).coerceIn(-extent, extent)
        panUp = (panUp + up).coerceIn(-extent, extent)
    }

    fun release(
        yawDegreesPerSecond: Double,
        pitchDegreesPerSecond: Double,
    ) {
        stop()
        if (!yawDegreesPerSecond.isFinite() || !pitchDegreesPerSecond.isFinite()) return
        val speed = hypot(yawDegreesPerSecond, pitchDegreesPerSecond)
        if (speed < STOP_SPEED) return
        val scale = minOf(UNIT, MAX_SPEED / speed)
        yawSpeed = yawDegreesPerSecond * scale
        pitchSpeed = pitchDegreesPerSecond * scale
    }

    fun stop() {
        spring = null
        yawSpeed = STATIONARY
        pitchSpeed = STATIONARY
    }

    fun reset(animated: Boolean = true) {
        stop()
        if (animated) {
            resetTime = START_TIME
            spring = Spring(wrap(yaw - openingYaw), pitch - openingPitch, distance - homeDistance, panRight, panUp)
        } else {
            yaw = openingYaw
            pitch = openingPitch
            distance = homeDistance
            panRight = ORIGIN
            panUp = ORIGIN
        }
    }

    /** Return whether another frame is needed. Integrate angular velocity exactly between frames. */
    fun advance(seconds: Double): Boolean {
        if (!seconds.isFinite() || seconds <= ORIGIN || !moving) return moving
        val motion = spring
        if (motion != null) {
            resetTime += seconds
            val t = settleFrequency * resetTime
            val remaining = (UNIT + t) * exp(-t)
            if (remaining < SETTLED_REMAINDER || !remaining.isFinite()) {
                reset(animated = false)
            } else {
                yaw = wrap(openingYaw + motion.yaw * remaining)
                pitch = openingPitch + motion.pitch * remaining
                distance = homeDistance + motion.distance * remaining
                panRight = motion.right * remaining
                panUp = motion.up * remaining
            }
        } else {
            val decay = exp(-seconds / DECAY_SECONDS)
            val integral = DECAY_SECONDS * (UNIT - decay)
            rotate(yawSpeed * integral, pitchSpeed * integral)
            yawSpeed *= decay
            pitchSpeed *= decay
            if (pitch == limits.bottom || pitch == limits.top) pitchSpeed = STATIONARY
            if (hypot(yawSpeed, pitchSpeed) < STOP_SPEED) stop()
        }
        return moving
    }

    fun view(): CameraOutput {
        val turn = Math.toRadians(yaw)
        val tilt = Math.toRadians(pitch)
        val sx = sin(turn)
        val cx = cos(turn)
        val sy = sin(tilt)
        val cy = cos(tilt)
        output.up[X] = -sx * sy
        output.up[Y] = cy
        output.up[Z] = -cx * sy
        output.target[X] = sphere.x + cx * panRight + output.up[X] * panUp
        output.target[Y] = sphere.y + output.up[Y] * panUp
        output.target[Z] = sphere.z - sx * panRight + output.up[Z] * panUp
        output.eye[X] = output.target[X] + distance * sx * cy
        output.eye[Y] = output.target[Y] + distance * sy
        output.eye[Z] = output.target[Z] + distance * cx * cy
        output.near = maxOf(sphere.radius * MIN_NEAR_RATIO, distance - sphere.radius * BOUNDS_PADDING)
        output.far = distance + sphere.radius * BOUNDS_PADDING
        return output
    }

    // The camera goes round against the finger, so that the near side of the object goes with it.
    private fun rotate(
        horizontal: Double,
        vertical: Double,
    ) {
        yaw = wrap(yaw - horizontal)
        pitch = (pitch + vertical).coerceIn(limits.bottom, limits.top)
    }

    private fun wrap(angle: Double): Double = ((angle + HALF_TURN) % TURN + TURN) % TURN - HALF_TURN

    private companion object {
        const val DECAY_SECONDS = 0.280
        const val MAX_SPEED = 360.0
        const val STOP_SPEED = 2.0
        const val FILL = 0.7
        const val SETTLED_REMAINDER = 0.0001
        const val MIN_NEAR_RATIO = 0.001
        const val BOUNDS_PADDING = 1.01
    }
}
