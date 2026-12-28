package studio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.engine.director.Deadline
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineProfile
import studio.engine.director.DeadlineTimer
import studio.engine.vm.Input
import studio.kernel.StoryInstant

internal class DeadlineTest {
    private val profile = DeadlineProfile { it * 2 }
    private val now = StoryInstant(1430)
    private val due = now + 20
    private val start = profile.bind(0, now, due)
    private val clear = emptySet<DeadlinePause>()

    @Test fun storyMinutesCrossMidnightAndAllowanceFollowsBothClamps() {
        assertEquals(40_000L, start.totalMs)
        assertEquals(80_000L, profile.bind(0, now, due, 2.0).totalMs)
        assertEquals(50_000L, profile.bind(0, now, now + 1, 2.0).totalMs)
        assertEquals(180_000L, profile.bind(0, now, now + 99, 2.0).totalMs)
    }

    @Test fun explicitWaitBypassesCurveAndRetainsOptionalClosingTime() {
        val fixed = DeadlineProfile { error("unused") }
        assertEquals(6_000L, fixed.bind(0, now, due, 2.0, 3).totalMs)
        assertEquals(due, fixed.bind(0, now, due, seconds = 3).closesAt)
        assertNull(fixed.bind(0, now, null, seconds = 3).closesAt)
    }

    @Test fun halfTimeSurvivesOverlappingReasonsAndOneHourAway() {
        val timer = DeadlineTimer(start) { _, _ -> error("early") }
        assertEquals(Deadline(0, 40_000, 40_000), timer.lifecycle(0, clear))
        val run = timer.run
        timer.tick(10_000, run)
        assertNull(timer.lifecycle(15_000, clear))
        val half = Deadline(0, 40_000, 20_000)
        assertEquals(half, timer.lifecycle(20_000, setOf(DeadlinePause.SETTINGS)))
        assertNull(timer.lifecycle(21_000, DeadlinePause.entries.toSet()))
        assertNull(timer.lifecycle(22_000, setOf(DeadlinePause.CALL)))
        assertEquals(half, timer.lifecycle(3_620_000, clear))
        timer.tick(4_000_000, run)
        assertEquals(20_000L, timer.snapshot?.remainingMs)
    }

    @Test fun restoredClockHasANewOriginAndExpiresExactlyOnce() {
        val timer = DeadlineTimer(start) { _, _ -> error("early") }
        timer.lifecycle(10_000, clear)
        timer.tick(30_000, timer.run)
        val seen = mutableListOf<Pair<StoryInstant?, Input.Timeout>>()
        val restored = DeadlineTimer(checkNotNull(timer.snapshot)) { at, input -> seen.add(at to input) }
        assertNull(restored.lifecycle(0, setOf(DeadlinePause.APP)))
        assertEquals(Deadline(0, 40_000, 20_000), restored.lifecycle(3_600_000, clear))
        val run = restored.run
        restored.tick(Long.MAX_VALUE, timer.run)
        restored.tick(3_619_999, run)
        assertEquals(1L, restored.snapshot?.remainingMs)
        restored.tick(3_620_000, run)
        restored.tick(3_620_001, run)
        assertNull(restored.lifecycle(3_620_002, clear))
        assertNull(restored.snapshot)
        assertEquals(listOf(due to Input.Timeout(0)), seen)
    }

    @Test fun rejectedExpiryRetainsZeroAndBlocksNestedCommit() {
        var attempts = 0
        lateinit var timer: DeadlineTimer
        timer = DeadlineTimer(profile.bind(0, due, due)) { _, _ ->
            attempts++
            assertNull(timer.lifecycle(99, clear))
            attempts == 2
        }
        assertNull(timer.lifecycle(0, clear))
        assertEquals(0L, timer.snapshot?.remainingMs)
        assertNull(timer.lifecycle(1, clear))
        assertNull(timer.snapshot)
        assertEquals(2, attempts)
    }

    @Test fun rejectsInvalidScalingAndCurve() {
        assertThrows(IllegalArgumentException::class.java) { profile.bind(0, now, due, Double.NaN) }
        assertThrows(IllegalArgumentException::class.java) { profile.bind(0, now, due, Double.MAX_VALUE) }
        assertThrows(IllegalArgumentException::class.java) { DeadlineProfile { Double.NaN }.bind(0, now, due) }
    }
}
