package studio.platform.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorBuilder
import org.robolectric.shadows.SensorEventBuilder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The phone's own list of listeners. A sheet that was put down must not go on waking the sensor. */
@Suppress("MagicNumber") // Synthetic poses.
@RunWith(RobolectricTestRunner::class)
internal class HeldTiltListenerTest {
    private val manager = RuntimeEnvironment.getApplication().getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lamps = mutableListOf<Pair<Float, Float>>()
    private val lamp get() = lamps.last()
    private val tilt = HeldTilt(manager, { Surface.ROTATION_0 }) { x, y -> lamps += x to y }
    private val sensor = SensorBuilder.newBuilder().setType(Sensor.TYPE_GAME_ROTATION_VECTOR).build()
    private var now = 0L

    @Test
    fun theSensorIsOnlyAskedWhileASheetIsInTheHand() {
        for (type in GROUND_TYPES + Sensor.TYPE_GAME_ROTATION_VECTOR) {
            withSensor(type)
            assertEquals("lifted", listOf(tilt), after(lifted = true))
            assertEquals("another app in front", emptyList<Any>(), after(lifted = true, resumed = false))
            assertEquals("back again", listOf(tilt), after(lifted = true))
            assertEquals("reduced motion", emptyList<Any>(), after(lifted = true, reduceMotion = true))
            after(lifted = true)
            assertEquals("put down", emptyList<Any>(), after(lifted = false))
        }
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

    /** Many cheap phones have no gyroscope. The pull of the ground tells it on a table, in a hand, over the head. */
    @Test
    fun aPhoneWithoutAGyroscopeTiltsByThePullOfTheGround() {
        for (type in GROUND_TYPES) {
            withSensor(type)
            for (pose in listOf(0.0, 45.0, 60.0, 150.0)) {
                pull(type, pose)
                assertEquals("As he holds it when he opens the page is the middle", NONE to NONE, lamp)
                pull(type, pose, right = RAISED)
                assertEquals("$type in $pose, right", LOW, lamp.first, NEAR)
                assertEquals("$type in $pose, right", NONE, lamp.second, NEAR)
                pull(type, pose + RAISED)
                assertEquals("$type in $pose, top", NONE, lamp.first, NEAR)
                assertEquals("$type in $pose, top", -LOW, lamp.second, NEAR)
                after(lifted = false)
            }
        }
    }

    /** A bus shakes slowly and fast, and he opens the page at any moment. The light stays away and does not flicker. */
    @Test
    fun inABusTheLightDoesNotFlicker() {
        withSensor(Sensor.TYPE_ACCELEROMETER)
        for (rhythm in listOf(3.0, 4.0, 5.0, 7.0, 10.0, 13.0)) {
            for (moment in 0..7) {
                val bus = Shake(BUS, rhythm, moment * PI / 4)
                pull(Sensor.TYPE_ACCELEROMETER, HELD, shake = bus)
                val away = lamps.maxOf { (x, y) -> hypot(x, y) }
                assertTrue("$bus moves the light by $away", away < STILL)
                pull(Sensor.TYPE_ACCELEROMETER, HELD, right = RAISED, shake = bus)
                val low = lamps.takeLast(SECOND).map { it.first }
                assertTrue("$bus lets it flicker by ${low.max() - low.min()}", low.max() - low.min() < STILL)
                assertEquals("$bus", LOW, low.average().toFloat(), NEAR)
                after(lifted = false)
            }
        }
    }

    /** What does not change draws nothing. A sensor is never quite still, the lamp is. */
    @Test
    fun aPhoneThatLiesStillAsksForNoFrame() {
        for (type in GROUND_TYPES) {
            withSensor(type)
            pull(type, HELD)
            pull(type, HELD, right = RAISED)
            repeat(2) { pull(type, HELD, right = RAISED, shake = Shake(NOISE)) }
            assertEquals("$type", 1, lamps.takeLast(SECOND).distinct().size)
            after(lifted = false)
        }
    }

    /** How hard, how many times a second, and where in its swing it begins. */
    private data class Shake(
        val by: Double,
        val rhythm: Double = 10.0,
        val from: Double = 0.0,
    ) {
        fun at(step: Int): Double = by * sin(2 * PI * rhythm * step / SECOND + from)
    }

    /** For three seconds: what pulls at a phone that stands [upright] by so many degrees, its right edge raised. */
    private fun pull(
        type: Int,
        upright: Double,
        right: Double = 0.0,
        shake: Shake = Shake(0.0),
    ) {
        after(lifted = true)
        val (up, side) = listOf(upright, right).map(Math::toRadians)
        val sensor = checkNotNull(manager.getDefaultSensor(type))
        val pull = listOf(cos(up) * sin(side), sin(up), cos(up) * cos(side)).map { it * GROUND }
        lamps.clear()
        repeat(3 * SECOND) { step ->
            now += STEP
            val away = shake.at(step)
            val event = SensorEventBuilder.newBuilder(sensor, pull.map { (it + away).toFloat() }.toFloatArray())
            shadowOf(manager).sendSensorEventToListeners(event.setTimestamp(now).build())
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

    private fun withSensor(type: Int = Sensor.TYPE_GAME_ROTATION_VECTOR) =
        shadowOf(manager).addSensor(SensorBuilder.newBuilder().setType(type).build())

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

        /** What a phone without a gyroscope may have, the finer one last. */
        val GROUND_TYPES = listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GRAVITY)
        const val GROUND = 9.81
        const val HELD = 45.0
        const val STEP = 20_000_000L
        const val SECOND = 50

        const val BUS = 1.5
        const val NOISE = 0.05

        /** Of the way to the rim. A light moves by less than anybody sees. */
        const val STILL = 0.02f
        const val SETTLED = 2_000_000_000L
        const val NONE = 0f

        /** 20 degrees of the 25 that take the lamp to the rim. */
        const val LOW = 0.8f
        const val NEAR = 0.04f
    }
}
