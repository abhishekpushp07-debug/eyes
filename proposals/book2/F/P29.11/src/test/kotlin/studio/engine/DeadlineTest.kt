package studio.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.engine.director.Deadline
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineProfile
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineStore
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

    private class Memory(override var current: DeadlineSave) : DeadlineStore {
        val journal = mutableListOf<Pair<StoryInstant?, Input>>()
        var rejectInput = false
        var rejectSave = false
        var loseReply = false

        override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
            if (current != expected || rejectSave || (input != null && rejectInput)) return false
            assertEquals(expected.occurrence, next.occurrence)
            assertEquals(expected.revision + 1, next.revision)
            assertEquals(input != null, next.wait == null)
            current = next
            if (input != null) {
                journal.add(at to input)
                if (loseReply) throw InterruptedException()
            }
            return true
        }
    }

    @Test fun callBeforeFirstRestoredTickFreezesUntilSettingsAlsoCloses() {
        val control = Memory(DeadlineSave(8, 0, start))
        val uninterrupted = checkNotNull(DeadlineTimer.restore(8, control))
        uninterrupted.lifecycle(0, clear)
        uninterrupted.tick(40_000, uninterrupted.run)
        assertEquals(listOf(due to Input.Timeout(0)), control.journal)

        val store = Memory(DeadlineSave(8, 0, start))
        val first = checkNotNull(DeadlineTimer.restore(8, store))
        first.lifecycle(0, clear)
        first.tick(20_000, first.run)
        val restored = checkNotNull(DeadlineTimer.restore(store.current, store))
        assertEquals(Deadline(0, 40_000, 20_000), restored.lifecycle(0, clear))
        val preCall = checkNotNull(restored.run)
        val paused = Deadline(0, 40_000, 19_750)
        assertEquals(paused, restored.lifecycle(250, setOf(DeadlinePause.CALL)))
        val frozen = store.current
        assertEquals(start.copy(remainingMs = 19_750), frozen.wait)
        assertNull(restored.lifecycle(500, setOf(DeadlinePause.CALL, DeadlinePause.SETTINGS)))
        assertNull(restored.lifecycle(1_000, setOf(DeadlinePause.SETTINGS)))
        restored.tick(30_000, preCall)
        assertNull(restored.run)
        assertEquals(paused, restored.lifecycle(3_600_000, clear))
        val fresh = checkNotNull(restored.run)
        assertNull(restored.lifecycle(3_600_000, clear))
        restored.tick(3_600_001, preCall)
        assertEquals(frozen, store.current)
        assertTrue(store.journal.isEmpty())
        restored.tick(3_619_749, fresh)
        assertEquals(1L, store.current.wait?.remainingMs)
        restored.tick(3_619_750, fresh)
        restored.tick(3_619_751, fresh)
        assertNull(store.current.wait)
        assertEquals(control.journal, store.journal)
    }

    @Test fun failedPauseCheckpointStopsTicksAndRetriesFromTheFrozenBudget() {
        val store = Memory(DeadlineSave(8, 0, start))
        val timer = checkNotNull(DeadlineTimer.restore(8, store))
        timer.lifecycle(0, clear)
        val run = timer.run
        store.rejectSave = true
        assertEquals(Deadline(0, 40_000, 20_000), timer.lifecycle(20_000, setOf(DeadlinePause.APP)))
        assertNull(timer.run)
        assertFalse(timer.letTimePass(30_000, run))
        timer.tick(40_000, run)
        assertEquals(start, store.current.wait)
        store.rejectSave = false
        assertEquals(Deadline(0, 40_000, 20_000), timer.lifecycle(3_620_000, clear))
        assertEquals(20_000L, store.current.wait?.remainingMs)
        assertTrue(store.journal.isEmpty())
    }

    @Test fun blockerAtExpiryStoresZeroAndDefersDispatchUntilClear() {
        for (reason in DeadlinePause.entries) {
            val store = Memory(DeadlineSave(8, 0, start))
            val timer = checkNotNull(DeadlineTimer.restore(8, store))
            timer.lifecycle(0, clear)
            val run = timer.run
            assertNull(timer.lifecycle(40_000, setOf(reason)))
            assertEquals(0L, store.current.wait?.remainingMs)
            assertFalse(timer.letTimePass(40_001, run))
            timer.tick(40_002, run)
            assertTrue(store.journal.isEmpty())
            assertNull(timer.lifecycle(50_000, clear))
            assertEquals(listOf(due to Input.Timeout(0)), store.journal)
        }
    }

    @Test fun manualAndNaturalExpiryCommitTheSamePairAndRetireTheRun() {
        for (manual in listOf(false, true)) {
            val store = Memory(DeadlineSave(8, 0, start))
            val timer = checkNotNull(DeadlineTimer.restore(8, store))
            timer.lifecycle(10, clear)
            val run = checkNotNull(timer.run)
            if (manual) assertTrue(timer.letTimePass(11, run)) else timer.tick(40_010, run)
            assertFalse(timer.letTimePass(40_011, run))
            assertFalse(timer.choose(40_012, run, 0))
            timer.tick(Long.MAX_VALUE, run)
            assertNull(timer.run)
            assertNull(timer.snapshot)
            assertNull(DeadlineTimer.restore(8, store))
            assertEquals(listOf(due to Input.Timeout(0)), store.journal)
        }
    }

    @Test fun pausedStaleAndReorderedPassActionsCannotResolveAWait() {
        val store = Memory(DeadlineSave(8, 0, start))
        val timer = checkNotNull(DeadlineTimer.restore(8, store))
        timer.lifecycle(0, clear)
        val before = timer.run
        timer.lifecycle(20_000, setOf(DeadlinePause.CALL))
        assertFalse(timer.letTimePass(21_000, before))
        assertFalse(timer.letTimePass(21_001, null))
        timer.lifecycle(3_620_000, clear)
        assertFalse(timer.letTimePass(Long.MAX_VALUE, before))
        assertFalse(timer.letTimePass(3_619_999, timer.run))
        assertEquals(20_000L, store.current.wait?.remainingMs)
        assertTrue(store.journal.isEmpty())
        assertTrue(timer.letTimePass(3_620_001, timer.run))
    }

    @Test fun restoringReclaimsOwnershipEvenAtIdenticalBudgetAndInteraction() {
        val store = Memory(DeadlineSave(8, 0, start))
        val first = checkNotNull(DeadlineTimer.restore(8, store))
        first.lifecycle(100, clear)
        first.tick(20_100, first.run)
        assertNull(DeadlineTimer.restore(9, store))
        val second = checkNotNull(DeadlineTimer.restore(8, store))
        val claimed = store.current
        val run = first.run
        first.tick(Long.MAX_VALUE, run)
        assertFalse(first.letTimePass(Long.MAX_VALUE, run))
        assertNull(first.lifecycle(Long.MAX_VALUE, setOf(DeadlinePause.APP)))
        assertEquals(claimed, store.current)
        assertEquals(Deadline(0, 40_000, 20_000), second.lifecycle(0, clear))
        assertFalse(second.letTimePass(1, run))
        store.current = store.current.copy(occurrence = 9)
        assertFalse(second.choose(1, second.run, 0))
        assertTrue(store.journal.isEmpty())
        assertEquals(20_000L, store.current.wait?.remainingMs)
    }

    @Test fun declinedPassSavesZeroAndRetriesOnlyWhenUnblocked() {
        val fixed = profile.bind(0, now, null, seconds = 3)
        val store = Memory(DeadlineSave(8, 0, fixed))
        val timer = checkNotNull(DeadlineTimer.restore(8, store))
        timer.lifecycle(0, clear)
        store.rejectInput = true
        assertFalse(timer.letTimePass(1, timer.run))
        assertNull(timer.run)
        assertEquals(0L, store.current.wait?.remainingMs)
        val recovered = Memory(store.current)
        val restored = checkNotNull(DeadlineTimer.restore(8, recovered))
        assertNull(restored.lifecycle(0, setOf(DeadlinePause.SETTINGS)))
        assertTrue(recovered.journal.isEmpty())
        assertNull(restored.lifecycle(10, clear))
        assertNull(restored.lifecycle(11, clear))
        assertEquals(listOf(null to Input.Timeout(0)), recovered.journal)
    }

    @Test fun lostCommitReplyCannotReplayOnRetryOrRestore() {
        val store = Memory(DeadlineSave(8, 0, start))
        val timer = checkNotNull(DeadlineTimer.restore(8, store))
        timer.lifecycle(0, clear)
        store.loseReply = true
        assertThrows(InterruptedException::class.java) { timer.letTimePass(1, timer.run) }
        assertNull(timer.lifecycle(2, clear))
        assertNull(DeadlineTimer.restore(8, store))
        assertEquals(listOf(due to Input.Timeout(0)), store.journal)
    }

    @Test fun zeroIsAnOrdinaryChoiceUntilTheExpiryBoundary() {
        for (ms in listOf(39_999L, 40_000L, 40_001L)) {
            val store = Memory(DeadlineSave(8, 0, start))
            val timer = checkNotNull(DeadlineTimer.restore(8, store))
            timer.lifecycle(0, clear)
            val run = timer.run
            assertFalse(timer.choose(0, run, -1))
            assertEquals(ms < 40_000, timer.choose(ms, run, 0))
            val expected = if (ms < 40_000) null to Input.Choose(0, 0) else due to Input.Timeout(0)
            timer.tick(40_100, run)
            assertFalse(timer.letTimePass(40_100, run))
            assertEquals(listOf(expected), store.journal)
            assertNull(store.current.wait)
        }
    }
}
