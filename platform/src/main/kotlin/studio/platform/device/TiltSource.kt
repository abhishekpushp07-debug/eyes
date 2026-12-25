package studio.platform.device

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.exp

/** Visible observer count and lifecycle determine whether we ever sample the sensor. */
internal class TiltSource(
    private val listen: (Boolean) -> Boolean,
) {
    private val horizontal = Axis()
    private val vertical = Axis()
    private var active = false
    private var previousNs: Long? = null
    val x: Float get() = horizontal.value
    val y: Float get() = vertical.value

    fun observe(
        visibleCount: Int,
        resumed: Boolean,
        reduceMotion: Boolean,
    ) {
        val wanted = visibleCount > NONE && resumed && !reduceMotion
        if (wanted == active) return
        active = listen(wanted) && wanted
        if (!active) {
            previousNs = null
            horizontal.reset()
            vertical.reset()
        }
    }

    fun sample(
        timeNs: Long,
        roll: Float,
        pitch: Float,
    ) {
        if (!active || !roll.isFinite() || !pitch.isFinite()) return
        val previous = previousNs
        if (previous != null && timeNs <= previous) return
        previousNs = timeNs
        if (previous == null) {
            horizontal.center = roll
            vertical.center = pitch
            return
        }
        val dt = (timeNs - previous) / NS_PER_MS
        val track = ONE - exp(-dt / FILTER_MS)
        val settle = ONE - exp(-dt / RECENTER_MS)
        horizontal.update(roll, track, settle)
        vertical.update(pitch, track, settle)
    }

    private class Axis {
        var center = ZERO
        var value = ZERO

        fun reset() {
            value = ZERO
            center = ZERO
        }

        fun update(
            angle: Float,
            track: Float,
            settle: Float,
        ) {
            val difference = angle - center
            val shortest = difference - FULL_TURN * kotlin.math.round(difference / FULL_TURN)
            center += shortest * settle
            val target = (shortest * (ONE - settle) / MAX_RADIANS).coerceIn(-ONE, ONE)
            value += (target - value) * track
        }
    }

    private companion object {
        const val NONE = 0
        const val ZERO = 0f
        const val ONE = 1f
        const val FILTER_MS = 120f
        const val RECENTER_MS = 500f
        const val FULL_TURN = 6.2831855f
        const val MAX_RADIANS = 0.35f
        const val NS_PER_MS = 1_000_000f
    }
}

/** UI-thread bridge. One game-vector listener is shared by the visible consumers. */
public class DeviceTilt(
    private val manager: SensorManager,
    private val changed: (Float, Float) -> Unit,
) : SensorEventListener {
    private val matrix = FloatArray(MATRIX_SIZE)
    private val angles = FloatArray(ANGLE_COUNT)
    private var count = NONE
    private var resumed = false
    private var reduced = false
    private val source = TiltSource(::listen)

    public fun subscribe(): () -> Unit {
        count++
        update()
        var attached = true
        return {
            if (attached) {
                count--
                attached = false
                update()
            }
        }
    }

    public fun lifecycle(
        resumed: Boolean,
        reduceMotion: Boolean,
    ) {
        this.resumed = resumed
        reduced = reduceMotion
        update()
    }

    private fun update() {
        source.observe(count, resumed, reduced)
        changed(source.x, source.y)
    }

    private fun listen(active: Boolean): Boolean {
        if (!active) {
            manager.unregisterListener(this)
            return false
        }
        val vector = manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: return false
        return manager.registerListener(this, vector, INTERVAL_US)
    }

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(matrix, event.values)
        SensorManager.getOrientation(matrix, angles)
        source.sample(event.timestamp, angles[ROLL], angles[PITCH])
        changed(source.x, source.y)
    }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int,
    ): Unit = Unit

    private companion object {
        const val MATRIX_SIZE = 9
        const val ANGLE_COUNT = 3
        const val ROLL = 2
        const val PITCH = 1
        const val INTERVAL_US = 33_333
        const val NONE = 0
    }
}
