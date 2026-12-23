package studio.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.platform.device.TiltSource

internal class TiltSourceTest {
    @Test
    fun onlyVisibleResumedConsumersRegisterAndTheNeutralAngleTracksThePlayer() {
        val subscriptions = mutableListOf<Boolean>()
        val source =
            TiltSource {
                subscriptions.add(it)
                it
            }
        source.observe(NONE, true, false)
        source.observe(ONE, false, false)
        assertTrue(subscriptions.isEmpty())
        source.observe(ONE, true, false)
        source.observe(ONE.inc(), true, false)
        source.sample(START, ZERO, ZERO)
        source.sample(STEP, ANGLE, -ANGLE)
        assertTrue(source.x in MIN_RESPONSE..MAX_RESPONSE)
        assertEquals(-source.x, source.y)
        for (time in STEP..END step STEP) source.sample(time, ANGLE, -ANGLE)
        assertEquals(ZERO, source.x, EPSILON)
        source.observe(ONE, true, true)
        source.sample(END + STEP, -ANGLE, ANGLE)
        assertEquals(ZERO, source.y)
        assertEquals(listOf(true, false), subscriptions)
    }

    @Test
    fun missingSensorNeverMoves() {
        val source = TiltSource { false }
        source.observe(ONE, true, false)
        source.sample(START, ZERO, ZERO)
        source.sample(STEP, ANGLE, ANGLE)
        assertEquals(ZERO, source.x)
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val START = 0L
        const val STEP = 30_000_000L
        const val END = 3_000_000_000L
        const val ZERO = 0f
        const val ANGLE = 0.35f
        const val MIN_RESPONSE = 0.1f
        const val MAX_RESPONSE = 0.3f
        const val EPSILON = 0.01f
    }
}
