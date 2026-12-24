package studio.apps.chat

import kotlinx.coroutines.launch
import studio.apps.chat.live.IdleNudge
import studio.apps.chat.live.IdleTimer
import studio.apps.chat.live.Nudge
import studio.apps.chat.live.NudgeTarget
import studio.apps.chat.live.WaitSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Virtual active milliseconds exercise threshold edges without sleeping.
@Suppress("MagicNumber")
class IdleNudgeTest {
    @Test
    fun pausedClocksRetainTimeAndTouchesDoNotRenewTheFirstPulse() {
        MediaSessionFixture().playing().use { time ->
            val clock = IdleTimer()
            val events = mutableListOf<Long>()

            fun start() =
                time.scope.launch {
                    clock.await(8L, NudgeTarget.SEND, time.clock::monotonicMs) { events.add(it.startedAtMs) }
                }
            val early = start()
            time.advance(12_000L)
            early.cancel()
            time.advance(20_000L)
            val resumed = start()
            time.advance(8_000L)
            assertEquals(listOf(40_000L), events)
            clock.touch()
            resumed.cancel()
            val afterTouch = start()
            time.advance(59_999L)
            assertEquals(listOf(40_000L), events)
            time.advance(1L)
            assertEquals(listOf(40_000L, 100_000L), events)
            afterTouch.cancel()
        }
    }

    @Test
    fun twoQuietNudgesOnlyDuringThisWait() {
        val collector = IdleNudge()
        val wait = WaitSample(7, NudgeTarget.SEND, 0)
        val times = listOf(0L, 19_999L, 20_000L, 20_001L, 59_999L, 60_000L, 60_001L, 100_000L)
        val events = times.mapNotNull { collector.advance(wait.copy(idleMs = it), it) }
        assertEquals(listOf(Nudge(wait.target, 20_000), Nudge(wait.target, 60_000)), events)
        assertNull(collector.advance(null, 110_000))
        assertNull(collector.advance(wait.copy(idleMs = 20_000), 130_000))
        val next = WaitSample(8, NudgeTarget.PROOF, 20_000)
        assertEquals(Nudge(next.target, 150_000), collector.advance(next, 150_000))
    }

    @Test
    fun pausesSettingsAndTouchDoNotCauseCatchUpBursts() {
        val collector = IdleNudge()
        val wait = WaitSample(7, NudgeTarget.OPTIONS, 20_000)
        assertNull(collector.advance(wait.copy(paused = true), 20_000))
        assertNull(collector.advance(wait.copy(enabled = false), 20_000))
        assertNull(collector.advance(wait.copy(idleMs = 0), 20_000))
        assertEquals(Nudge(wait.target, 40_000), collector.advance(wait, 40_000))
        assertNull(collector.advance(wait.copy(idleMs = 0), 50_000))
        assertNull(collector.advance(wait, 70_000))
        val late = wait.copy(input = 8, idleMs = 75_000)
        assertEquals(Nudge(wait.target, 145_000), collector.advance(late, 145_000))
        assertNull(collector.advance(late, 145_001))
    }

    @Test
    fun sendPulsesTwiceAndProofBrightensOnce() {
        val send = Nudge(NudgeTarget.SEND, 10)
        val proof = Nudge(NudgeTarget.PROOF, 10)
        assertEquals(0f, send.fraction(9))
        assertEquals(1f, send.brightness(send.fraction(210)))
        assertTrue(send.brightness(send.fraction(410)) < 0.001f)
        assertEquals(1f, send.brightness(send.fraction(610)))
        assertEquals(1f, proof.brightness(proof.fraction(410)))
        assertEquals(0f, send.brightness(send.fraction(810)))
    }
}
