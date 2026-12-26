package studio.media

import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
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
    fun audibleGainStartsAboveTheThresholdAndTheCustomRampEndsOnTime() {
        state.target(0.15f, 0)
        assertEquals(0f, gain)
        state.target(0.151f, 0)
        assertTrue(gain > 0f)
        state.reset()
        state.target(1f, 900)
        time = 450L
        assertTrue(state.tick())
        assertEquals(0.5f, state.level.floatValue)
        time = 899L
        assertTrue(state.tick())
        time++
        assertFalse(state.tick())
        assertEquals(1f, gain)
    }

    @Test
    fun bandCollectorsReceiveOneUpdatePerCrossing() =
        runBlocking {
            val seen = mutableListOf<Band>()
            val job = state.band.onEach { seen.add(it) }.launchIn(this)
            try {
                yield()
                for (level in listOf(0.25f, 0.28f, 0.5f, 0.75f, 0.7f, 0.699f, 0.45f, 0.449f, 0.2f, 0.199f)) {
                    state.target(level, 0)
                    yield()
                }
                val expected = Band.entries + listOf(Band.ALERT, Band.UNEASY, Band.CALM)
                assertEquals(expected, seen)
            } finally {
                job.cancel()
            }
        }

    @Test
    fun hysteresisAtAllThreeEdges() {
        state.reset()
        for (i in 1..3) {
            val threshold = i / 4f
            state.target(threshold, 0)
            assertEquals(i, state.band.value.ordinal)
            state.target(threshold - 0.05f, 0)
            assertEquals(i, state.band.value.ordinal)
            state.target(threshold - 0.051f, 0)
            assertEquals(i - 1, state.band.value.ordinal)
        }
        state.target(Float.NaN, 0)
        assertEquals(Band.CALM, state.band.value)
    }
}
