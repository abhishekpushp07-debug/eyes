package studio.platform.device

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A lamp that hangs in the room, straight above the page at the moment it was lifted. The page turns under it, so the light
 * comes in from the edge that is raised and stays for as long as the hand does. Measured from the pose itself and not from
 * the ground: a phone that is read upright tilts as well as one on a table, and turning it in its own plane moves nothing.
 */
internal class HeldPose(
    private val listen: (Boolean) -> Boolean,
) {
    private val overhead = FloatArray(AXES)
    private var active = false
    private var previousNs: Long? = null
    private var aimX = ZERO
    private var aimY = ZERO

    /** To the right and down, as on the page. 1 is the rim, where the light lies flat. */
    var x: Float = ZERO
        private set
    var y: Float = ZERO
        private set

    fun observe(
        lifted: Boolean,
        resumed: Boolean,
        reduceMotion: Boolean,
    ) {
        val wanted = lifted && resumed && !reduceMotion
        if (wanted == active) return
        active = listen(wanted) && wanted
        if (active) return
        previousNs = null
        aimX = ZERO
        aimY = ZERO
        x = ZERO
        y = ZERO
    }

    /** [turn] takes the phone's axes to the room's, three rows of three. */
    fun sample(
        timeNs: Long,
        turn: FloatArray,
    ) {
        if (!active || !turn.all(Float::isFinite)) return
        val previous = previousNs
        if (previous != null && timeNs <= previous) return
        previousNs = timeNs
        if (previous == null) {
            for (axis in overhead.indices) overhead[axis] = turn[axis * AXES + OUT]
            return
        }
        aim(turn)
        val track = RIM - exp((previous - timeNs) / SMOOTH_NS)
        val reach = maxOf(REACH, hypot(aimX, aimY))
        x += (aimX / reach - x) * track
        y += (aimY / reach - y) * track
    }

    /** The aim is pulled behind the hand on a short lead: trembling never tightens it. */
    private fun aim(turn: FloatArray) {
        val out = lamp(turn, OUT)
        if (out <= ZERO) return // The page faces away: the lamp waits instead of jumping to the other side.
        val right = atan2(lamp(turn, RIGHT), out)
        val down = -atan2(lamp(turn, UP), out)
        aimX = aimX.coerceIn(right - TREMBLE, right + TREMBLE)
        aimY = aimY.coerceIn(down - TREMBLE, down + TREMBLE)
    }

    /** How far the lamp lies along one [axis] of the phone. */
    private fun lamp(
        turn: FloatArray,
        axis: Int,
    ): Float = overhead.indices.fold(ZERO) { sum, row -> sum + turn[row * AXES + axis] * overhead[row] }

    private companion object {
        const val AXES = 3
        const val RIGHT = 0
        const val UP = 1
        const val OUT = 2
        const val ZERO = 0f
        const val RIM = 1f
        const val TREMBLE = 0.010472f // 0.6 degrees
        const val REACH = 0.436332f - TREMBLE // 25 degrees of the hand, less the lead
        const val SMOOTH_NS = 80_000_000f
    }
}

/** The mean of what came in the last third of a second. A bus shakes at least three times a second, and that is gone in it. */
private class Lately {
    private val times = LongArray(MOST)
    private val values = Array(MOST) { FloatArray(AXES) }
    private var next = EMPTY
    private var held = EMPTY

    fun forget() {
        held = EMPTY
    }

    fun mean(
        timeNs: Long,
        now: FloatArray,
        mean: FloatArray,
    ) {
        times[next] = timeNs
        now.copyInto(values[next], endIndex = AXES)
        next = next.inc() % MOST
        held = minOf(held.inc(), MOST)
        while (timeNs - times[back(held)] >= SPAN_NS) held--
        val rows = (held downTo LATEST).map { values[back(it)] }
        for (axis in mean.indices) mean[axis] = rows.sumOf { it[axis].toDouble() }.toFloat() / held
    }

    private fun back(ago: Int): Int = (next - ago + MOST) % MOST

    companion object {
        const val AXES = 3
        private const val EMPTY = 0
        private const val LATEST = 1
        const val SPAN_NS = 320_000_000L

        /** Enough for a sensor that tells two hundred times a second. */
        private const val MOST = 64
    }
}

/**
 * The pose of a phone without a gyroscope, read from where the ground pulls. Whether he turns round with it nobody can tell,
 * so it says he does not. A bus pulls as well, so the pull is weighed over a third of a second, and what comes out once more.
 */
internal class GroundPose {
    private val first = Lately()
    private val again = Lately()
    private val pull = FloatArray(Lately.AXES)
    private var startNs: Long? = null

    fun forget() {
        startNs = null
        first.forget()
        again.forget()
    }

    /** Writes the [turn] that takes the phone's axes to the room's. False until both have weighed a whole span. */
    fun sample(
        timeNs: Long,
        now: FloatArray,
        turn: FloatArray,
    ): Boolean {
        val start = startNs ?: timeNs.also { startNs = it }
        first.mean(timeNs, now, pull)
        again.mean(timeNs, pull, pull)
        if (timeNs - start < Lately.SPAN_NS + Lately.SPAN_NS) return false
        write(turn)
        return true
    }

    private fun write(turn: FloatArray) {
        val (x, y, z) = pull
        // On its edge a phone cannot tell a turn in its own plane from a raised side. There the side counts less and less.
        val edge = LEAST * hypot(hypot(x, y), z)
        val roll = atan(-x * z / maxOf(z * z, edge * edge))
        val pitch = atan2(y, z * cos(roll) - x * sin(roll))
        val rows =
            floatArrayOf(
                cos(roll),
                NONE,
                sin(roll),
                sin(pitch) * sin(roll),
                cos(pitch),
                -sin(pitch) * cos(roll),
                -cos(pitch) * sin(roll),
                sin(pitch),
                cos(pitch) * cos(roll),
            )
        rows.copyInto(turn)
    }

    private companion object {
        const val NONE = 0f
        const val LEAST = 0.35f
    }
}

/**
 * UI-thread bridge for the one sheet in the hand. Without a gyroscope the pull of the ground tells the tilt. Without any sensor
 * the lamp stays overhead and the finger moves it.
 * [rotation] is `Display.getRotation` of the screen that shows the sheet. It is asked every time, because a screen that turns
 * by half tells nobody.
 */
public class HeldTilt(
    private val manager: SensorManager,
    private val rotation: () -> Int,
    private val changed: (x: Float, y: Float) -> Unit,
) : SensorEventListener {
    private val turn = FloatArray(TURN_SIZE)
    private val ground = GroundPose()
    private val pose = HeldPose(::listen)

    /** Call with every change of the three, and with [lifted] false when the sheet leaves the screen. */
    public fun observe(
        lifted: Boolean,
        resumed: Boolean,
        reduceMotion: Boolean,
    ) {
        pose.observe(lifted, resumed, reduceMotion)
        tell()
    }

    private fun listen(active: Boolean): Boolean {
        if (!active) {
            manager.unregisterListener(this)
            return false
        }
        ground.forget()
        val sensor = SENSORS.firstNotNullOfOrNull(manager::getDefaultSensor) ?: return false
        return manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(turn, event.values)
        } else if (!ground.sample(event.timestamp, event.values, turn)) {
            return
        }
        pose.sample(event.timestamp, turn)
        tell()
    }

    /** From the phone's own axes to those of the screen as it is read now. */
    private fun tell() =
        when (rotation()) {
            Surface.ROTATION_90 -> changed(pose.y, -pose.x)
            Surface.ROTATION_180 -> changed(-pose.x, -pose.y)
            Surface.ROTATION_270 -> changed(-pose.y, pose.x)
            else -> changed(pose.x, pose.y)
        }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int,
    ): Unit = Unit

    private companion object {
        const val TURN_SIZE = 9

        /** The first is made with a gyroscope, which many cheap phones do not have. */
        val SENSORS = listOf(Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER)
    }
}
