package studio.platform.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorBuilder

/** The phone's own list of listeners. A sheet that was put down must not go on waking the sensor. */
@RunWith(RobolectricTestRunner::class)
internal class HeldTiltListenerTest {
    private val manager = RuntimeEnvironment.getApplication().getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val tilt = HeldTilt(manager) { _, _ -> }

    @Test
    fun theSensorIsOnlyAskedWhileASheetIsInTheHand() {
        shadowOf(manager).addSensor(SensorBuilder.newBuilder().setType(Sensor.TYPE_GAME_ROTATION_VECTOR).build())
        assertEquals("lifted", listOf(tilt), after(lifted = true))
        assertEquals("another app in front", emptyList<Any>(), after(lifted = true, resumed = false))
        assertEquals("back again", listOf(tilt), after(lifted = true))
        assertEquals("reduced motion", emptyList<Any>(), after(lifted = true, reduceMotion = true))
        after(lifted = true)
        assertEquals("put down", emptyList<Any>(), after(lifted = false))
    }

    @Test
    fun aPhoneWithoutTheSensorListensToNothing() = assertEquals(emptyList<Any>(), after(lifted = true))

    private fun after(
        lifted: Boolean,
        resumed: Boolean = true,
        reduceMotion: Boolean = false,
    ): List<Any> {
        tilt.observe(lifted, resumed, reduceMotion)
        return shadowOf(manager).listeners.toList()
    }
}
