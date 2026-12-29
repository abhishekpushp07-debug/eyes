package studio.script.model.story

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber") // Frame rates and times counted by hand.
internal class FrameClockTest {
    @Test
    fun everyFrameOfTwoMinutesSurvivesTheTripToMillisecondsAndBack() {
        for (fps in listOf(24, 25, 30)) {
            val clock = assertNotNull(FrameClock.of(120 * fps, fps))
            for (frame in 0 until clock.frames) {
                val opens = clock.millisAt(frame)
                assertEquals(frame, clock.frameAt(opens), "$fps fps, frame $frame")
                if (frame > 0) assertEquals(frame - 1, clock.frameAt(opens - 1), "$fps fps, before frame $frame")
            }
            assertEquals(120_000, clock.durationMs)
        }
    }

    @Test
    fun timesAndFramesOutsideTheClipRestOnItsEdges() {
        val clock = assertNotNull(FrameClock.of(10, 25))
        assertEquals(0, clock.frameAt(Long.MIN_VALUE))
        assertEquals(9, clock.frameAt(Long.MAX_VALUE))
        assertEquals(360, clock.millisAt(Int.MAX_VALUE))
        assertEquals(400, clock.durationMs)
    }

    @Test
    fun numbersNoClipCanHaveGiveNoClock() {
        for ((frames, fps) in listOf(0 to 25, -1 to 25, 10 to 0, 10 to 1_001)) assertNull(FrameClock.of(frames, fps))
    }
}
