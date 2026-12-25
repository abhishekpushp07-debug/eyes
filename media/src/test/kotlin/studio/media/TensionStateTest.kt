package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.tension.Band
import studio.media.tension.TensionState

@Suppress("MagicNumber") // Fixed clock, band and gain boundaries.
internal class TensionStateTest {
    private var time = 0L
    private var gain = 0f
    private val state = TensionState({ time }) { gain = it }

    @Test
    fun continuousRiseAndFallAndReset() {
        state.target(1f)
        time = 2_000L
        assertTrue(state.tick())
        assertEquals(0.5f, state.level.floatValue)
        time = 4_000L
        assertFalse(state.tick())
        assertEquals(1f, gain)
        state.target(0f)
        time = 8_000L
        assertTrue(state.tick())
        assertEquals(0.5f, state.level.floatValue)
        time = 12_000L
        assertFalse(state.tick())
        assertEquals(0f, gain)
        state.target(1f, 200)
        time += 100
        assertTrue(state.tick())
        state.reset(0.14f)
        assertEquals(0f, gain)
        assertFalse(state.tick())
    }

    @Test
    fun hysteresisAtAllThreeEdges() {
        state.reset()
        for (i in 1..3) {
            val threshold = i / 4f
            state.target(threshold, 0)
            assertEquals(i, state.band.value.ordinal)
            state.target(threshold - 0.04f, 0)
            assertEquals(i, state.band.value.ordinal)
            state.target(threshold - 0.06f, 0)
            assertEquals(i - 1, state.band.value.ordinal)
        }
        state.target(Float.NaN, 0)
        assertEquals(Band.CALM, state.band.value)
    }
}
