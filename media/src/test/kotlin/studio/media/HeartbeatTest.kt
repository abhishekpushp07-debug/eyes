package studio.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.media.haptics.Capabilities
import studio.media.haptics.HapticGate
import studio.media.haptics.HapticPlayer
import studio.media.haptics.HapticPriority
import studio.media.haptics.Heartbeat
import studio.media.haptics.Primitive
import studio.media.haptics.Pulse
import studio.media.tension.Band

@Suppress("MagicNumber") // Fixed virtual beat and interruption times.
internal class HeartbeatTest {
    @Test
    fun rejectedBeatCannotStopALongerNativeRingOnTouch() {
        val hardware = Capabilities(true, true, setOf(1), mapOf(1 to 90))
        val gate = HapticGate(interactive = true, systemEnabled = true, enabled = true, light = false)
        var starts = 0
        var stops = 0
        val player = HapticPlayer(hardware, { starts++ }, { stops++ })
        val parts = listOf(Primitive(1, 1f, 0))
        val fallback = listOf(Pulse(20, 128))
        var now = 0L

        fun send(priority: HapticPriority) = player.request(priority, parts, fallback, gate, now)

        val pulse = Heartbeat({ send(HapticPriority.HEARTBEAT) }, player::stop)
        assertTrue(send(HapticPriority.RING))
        // The fallback has ended, but the measured primitive is still ringing.
        now = 30
        pulse.tick(now, Band.PEAK, 1f, false, false)
        pulse.silence()
        assertEquals(1, starts)
        assertEquals(0, stops)
        now += Heartbeat.period(1f)
        pulse.tick(now, Band.PEAK, 1f, false, false)
        assertEquals(2, starts)
        pulse.silence()
        assertEquals(1, stops)
    }

    @Test
    fun overlappingBeatDoesNotLoseOwnershipOfTheFirstPulse() {
        var attempts = 0
        var stops = 0
        val pulse = Heartbeat({ ++attempts == 1 }, { stops++ })
        pulse.tick(0, Band.PEAK, 1f, false, false)
        pulse.tick(Heartbeat.period(1f), Band.PEAK, 1f, false, false)
        pulse.silence()
        pulse.silence()
        assertEquals(2, attempts)
        assertEquals(1, stops)
    }

    @Test
    fun pulseFollowsTempoButYieldsToTouchAndOtherRequests() {
        var beats = 0
        var stops = 0
        val pulse =
            Heartbeat(
                {
                    beats++
                    true
                },
                { stops++ },
            )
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
