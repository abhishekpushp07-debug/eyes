package studio.platform.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Suppress("MagicNumber") // Synthetic poses.
internal class HeldTiltTest {
    private val asked = mutableListOf<Boolean>()
    private val lamp = HeldPose { asked.add(it) && it }
    private var now = START

    @Test
    fun theLampStaysWhereTheHandHoldsIt() {
        lift(FLAT)
        hold(leftDown(HELD), ONE_STEP)
        assertEquals("80 ms of smoothing", 0.176, lamp.x.toDouble(), PER_CENT)
        hold(leftDown(HELD), SETTLE)
        val settled = lamp.x
        assertEquals(HELD / RIM, settled.toDouble(), PER_CENT)
        hold(leftDown(HELD), TEN_SECONDS)
        assertEquals(settled, lamp.x)
        assertEquals(ZERO, lamp.y)
        hold(leftDown(HELD * 2), SETTLE)
        assertEquals("The rim is as low as it goes", ONE, lamp.x, EPSILON)
        hold(FLAT, SETTLE)
        assertEquals(ZERO, lamp.x, TREMBLE_LEFT)
    }

    @Test
    fun theLightComesFromTheEdgeThatIsRaised() {
        lift(FLAT)
        hold(leftDown(-HELD), SETTLE)
        assertTrue(lamp.x < -LOW)
        hold(topDown(-HELD), SETTLE)
        assertEquals(ZERO, lamp.x, TREMBLE_LEFT)
        assertTrue("The near edge down brings the light from the top", lamp.y < -LOW)
    }

    @Test
    fun tremblingMovesNothing() {
        lift(FLAT)
        for (pose in listOf(FLAT, leftDown(HELD), topDown(HELD))) {
            hold(pose, TEN_SECONDS)
            val held = lamp.x to lamp.y
            shake(pose, times = 1) // The lead goes slack once, by less than the eye can see.
            val still = lamp.x to lamp.y
            assertEquals(held.first, still.first, TREMBLE_LEFT)
            assertEquals(held.second, still.second, TREMBLE_LEFT)
            shake(pose, STEPS) { assertEquals(still, lamp.x to lamp.y) }
        }
    }

    private fun shake(
        pose: FloatArray,
        times: Int,
        after: () -> Unit = {},
    ) = repeat(times) {
        for (shake in listOf(TREMBLE, -TREMBLE)) {
            hold(pose * leftDown(shake) * topDown(shake / 2), SETTLE)
            after()
        }
    }

    /** The case a roll read from the ground gets wrong: a phone held upright, and one held over the reader's head. */
    @Test
    fun everyPoseTiltsAlikeAndTheHalfTurnDoesNotSpinTheLamp() {
        for (pose in listOf(topDown(-UPRIGHT), leftDown(HALF_TURN - 1), topDown(-UPRIGHT) * leftDown(HALF_TURN - 1))) {
            now += STEP
            val lamp = HeldPose { it }.also { it.observe(lifted = true, resumed = true, reduceMotion = false) }
            var last = ZERO
            repeat(STEPS) { step ->
                now += STEP
                lamp.sample(now, pose * leftDown(HELD * minOf(step, RAMP) / RAMP))
                assertTrue("No step back and no jump", lamp.x - last in ZERO..JUMP)
                last = lamp.x
            }
            assertEquals(HELD / RIM, lamp.x.toDouble(), PER_CENT)
        }
    }

    @Test
    fun aPageThatFacesAwayKeepsItsLight() {
        lift(FLAT)
        hold(leftDown(UPRIGHT - 1), SETTLE)
        for (angle in listOf(HALF_TURN - 1, HALF_TURN + 1)) {
            hold(leftDown(angle), SETTLE)
            assertEquals(ONE, lamp.x, EPSILON)
        }
        hold(FloatArray(FLAT.size) { Float.NaN }, ONE_STEP)
        assertEquals(ONE, lamp.x, EPSILON)
    }

    @Test
    fun turningThePageInItsOwnPlaneMovesNothing() {
        lift(FLAT)
        hold(turn(HELD, 0, 1), SETTLE)
        assertEquals(ZERO to ZERO, lamp.x to lamp.y)
    }

    @Test
    fun itListensOnlyWhileASheetIsInTheHand() {
        lamp.observe(lifted = false, resumed = true, reduceMotion = false)
        lamp.observe(lifted = true, resumed = false, reduceMotion = false)
        lamp.observe(lifted = true, resumed = true, reduceMotion = true)
        assertTrue(asked.isEmpty())
        lift(FLAT)
        lamp.observe(lifted = true, resumed = true, reduceMotion = false)
        hold(leftDown(HELD), SETTLE)
        lamp.observe(lifted = false, resumed = true, reduceMotion = false)
        assertEquals(listOf(true, false), asked)
        hold(leftDown(HELD), SETTLE)
        assertEquals("Put down, it is overhead again", ZERO, lamp.x)
        lift(leftDown(HELD))
        hold(leftDown(HELD), SETTLE)
        assertEquals("The next sheet starts from the pose it is lifted in", ZERO, lamp.x)
    }

    @Test
    fun aPhoneWithoutTheSensorKeepsTheLampOverhead() {
        val lamp = HeldPose { false }
        lamp.observe(lifted = true, resumed = true, reduceMotion = false)
        lamp.sample(START, FLAT)
        lamp.sample(START + STEP, leftDown(HELD))
        assertEquals(ZERO, lamp.x)
    }

    private fun lift(pose: FloatArray) {
        lamp.observe(lifted = true, resumed = true, reduceMotion = false)
        hold(pose, ONE_STEP)
    }

    private fun hold(
        pose: FloatArray,
        forNs: Long,
    ) {
        val until = now + forNs
        while (now < until) {
            now += STEP
            lamp.sample(now, pose)
        }
    }

    private fun leftDown(degrees: Double) = turn(degrees, 0, 2)

    private fun topDown(degrees: Double) = turn(-degrees, 1, 2)

    /** The plain turn that takes axis [from] towards axis [to], phone to room, three rows of three. */
    private fun turn(
        degrees: Double,
        from: Int,
        to: Int,
    ): FloatArray {
        val angle = degrees * PI / HALF_TURN
        val turn = FLAT.copyOf()
        turn[from * SIDE + from] = cos(angle).toFloat()
        turn[to * SIDE + to] = cos(angle).toFloat()
        turn[to * SIDE + from] = sin(angle).toFloat()
        turn[from * SIDE + to] = -sin(angle).toFloat()
        return turn
    }

    private operator fun FloatArray.times(other: FloatArray) =
        FloatArray(size) { at ->
            (0 until SIDE).sumOf { (this[at / SIDE * SIDE + it] * other[it * SIDE + at % SIDE]).toDouble() }.toFloat()
        }

    private companion object {
        const val SIDE = 3
        val FLAT = FloatArray(SIDE * SIDE) { if (it % (SIDE + 1) == 0) 1f else 0f }
        const val ZERO = 0f
        const val ONE = 1f
        const val START = 1_000_000_000L
        const val STEP = 20_000_000L
        const val ONE_STEP = STEP
        const val SETTLE = 2_000_000_000L
        const val TEN_SECONDS = 10_000_000_000L
        const val STEPS = 200
        const val RAMP = 50
        const val HELD = 20.0
        const val RIM = 25.0
        const val LOW = 0.7f
        const val PER_CENT = 0.008
        const val EPSILON = 1e-6f
        const val TREMBLE = 0.5
        const val TREMBLE_LEFT = 0.025f
        const val JUMP = 0.05f
        const val UPRIGHT = 90.0
        const val HALF_TURN = 180.0
    }
}
