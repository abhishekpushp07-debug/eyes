package studio.platform.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorBuilder
import org.robolectric.shadows.SensorEventBuilder
import kotlin.math.cos
import kotlin.math.sin

/** The phone's own list of listeners. A sheet that was put down must not go on waking the sensor. */
@Suppress("MagicNumber") // Synthetic poses.
@RunWith(RobolectricTestRunner::class)
internal class HeldTiltListenerTest {
    private val manager = RuntimeEnvironment.getApplication().getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val tilt = HeldTilt(manager, { Surface.ROTATION_0 }) { _, _ -> }
    private val sensor = SensorBuilder.newBuilder().setType(Sensor.TYPE_GAME_ROTATION_VECTOR).build()
    private var now = 0L

    @Test
    fun theSensorIsOnlyAskedWhileASheetIsInTheHand() {
        withSensor()
        assertEquals("lifted", listOf(tilt), after(lifted = true))
        assertEquals("another app in front", emptyList<Any>(), after(lifted = true, resumed = false))
        assertEquals("back again", listOf(tilt), after(lifted = true))
        assertEquals("reduced motion", emptyList<Any>(), after(lifted = true, reduceMotion = true))
        after(lifted = true)
        assertEquals("put down", emptyList<Any>(), after(lifted = false))
    }

    @Test
    fun aPhoneWithoutTheSensorListensToNothing() = assertEquals(emptyList<Any>(), after(lifted = true))

    /** The reader sees the page upright while the phone under it lies on any of its four sides. */
    @Test
    fun theLightComesFromTheEdgeOfTheScreenThatIsRaised() {
        withSensor()
        for (rotation in listOf(Surface.ROTATION_0, Surface.ROTATION_90, Surface.ROTATION_180, Surface.ROTATION_270)) {
            var lamp = NONE to NONE
            val tilt = HeldTilt(manager, { rotation }) { x, y -> lamp = x to y }
            tilt.observe(lifted = true, resumed = true, reduceMotion = false)
            hold(rotation)
            hold(rotation, right = RAISED)
            assertEquals("$rotation, right", LOW, lamp.first, NEAR)
            assertEquals("$rotation, right", NONE, lamp.second, NEAR)
            hold(rotation, top = RAISED)
            assertEquals("$rotation, top", NONE, lamp.first, NEAR)
            assertEquals("$rotation, top", -LOW, lamp.second, NEAR)
            tilt.observe(lifted = false, resumed = true, reduceMotion = false)
        }
    }

    /** The phone turned by quarters under the page, then one edge of the page raised, as the sensor tells it. */
    private fun hold(
        quarters: Int,
        right: Double = 0.0,
        top: Double = 0.0,
    ) {
        val (x, y, z) = listOf(top, -right, quarters * QUARTER).map { sin(Math.toRadians(it / 2)) }
        val still = cos(Math.toRadians((right + top) / 2))
        val under = cos(Math.toRadians(quarters * QUARTER / 2))
        val vector = listOf(x * under + y * z, y * under - x * z, still * z, still * under)
        now += SETTLED
        val event = SensorEventBuilder.newBuilder(sensor, vector.map(Double::toFloat).toFloatArray()).setTimestamp(now)
        shadowOf(manager).sendSensorEventToListeners(event.build())
    }

    private fun withSensor() = shadowOf(manager).addSensor(sensor)

    private fun after(
        lifted: Boolean,
        resumed: Boolean = true,
        reduceMotion: Boolean = false,
    ): List<Any> {
        tilt.observe(lifted, resumed, reduceMotion)
        return shadowOf(manager).listeners.toList()
    }

    private companion object {
        const val QUARTER = 90.0
        const val RAISED = 20.0
        const val SETTLED = 2_000_000_000L
        const val NONE = 0f

        /** 20 degrees of the 25 that take the lamp to the rim. */
        const val LOW = 0.8f
        const val NEAR = 0.04f
    }
}
