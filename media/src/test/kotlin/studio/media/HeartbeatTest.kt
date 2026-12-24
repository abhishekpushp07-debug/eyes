package studio.media

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.media.haptics.Heartbeat
import studio.media.tension.Band

@Suppress("MagicNumber") // Fixed virtual beat and interruption times.
internal class HeartbeatTest {
    @Test
    fun pulseFollowsTempoButYieldsToTouchAndOtherRequests() {
        var beats = 0
        var stops = 0
        val pulse = Heartbeat({ beats++ }, { stops++ })
        assertEquals(1100L, Heartbeat.period(0.75f))
        assertEquals(750L, Heartbeat.period(1f))

        fun tick(
            ms: Long,
            touch: Boolean = false,
            busy: Boolean = false,
        ) {
            pulse.tick(ms, Band.PEAK, 1f, touch, busy)
        }
        tick(0)
        tick(300, touch = true)
        tick(750, touch = true)
        tick(900)
        assertEquals(1, beats)
        assertEquals(1, stops)
        tick(1500)
        tick(1600, busy = true)
        tick(2250, busy = true)
        tick(2300)
        assertEquals(2, beats)
        tick(3000)
        assertEquals(3, beats)
        tick(20_000)
        tick(21_000)
        assertEquals(3, beats)
        pulse.tick(21_001, Band.CALM, 0f, false, false)
        tick(21_002)
        assertEquals(4, beats)
    }
}
