package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import studio.engine.director.StageSleep
import studio.script.compiler.bind.LockStageBinding as Lock
import studio.script.compiler.bind.LockStageBinding.Kind

class LockStageBindingTest {
    private fun stage(id: Int, seconds: String? = null, lock: String? = "true") =
        Lock.Stage(id, Kind.OUTCOME, read = mapOf("lock" to lock, "settle" to seconds)::get)

    @Test fun noPartialScheduleOnFourthLock() {
        val result = Lock.episode((1..4).map { stage(it) })
        assertEquals("BIND_LOCK_TOO_MANY", result.error)
        assertEquals(4, result.at)
        assertEquals(emptyMap<Int, Long>(), result.locks)
        assertNull(Lock.episode((1..3).map { stage(it) }).error)
    }

    @Test fun protectedAnchors() {
        val event = stage(1)
        fun error(s: Lock.Stage<Int>) = Lock.episode(listOf(s)).error
        assertEquals("BIND_LOCK_LAST", error(event.copy(last = true)))
        assertEquals("BIND_LOCK_KIND", error(event.copy(kind = Kind.OTHER)))
        assertEquals("BIND_LOCK_SPAN", error(event.copy(realTime = true)))
        assertEquals("BIND_LOCK_SPAN", error(event.copy(deadline = true)))
        assertEquals("BIND_LOCK_DUPLICATE", Lock.episode(listOf(event, event)).error)
    }

    @Test fun ordinaryStagesDoNotSpendSlots() {
        val stages = listOf(stage(1, lock = null), stage(2, lock = "false"), stage(3).copy(kind = Kind.NARRATION))
        assertEquals(mapOf(3 to 0L), Lock.episode(stages).locks)
        assertEquals("BIND_LOCK_VALUE", Lock.episode(listOf(stage(4, lock = "yes"))).error)
        assertEquals("BIND_LOCK_SETTLE", Lock.episode(listOf(stage(5, "0", "false"))).error)
    }

    @Test fun durationBounds() {
        for (bad in listOf("-0.01", "NaN", "Infinity", "", "1e999999", "9223372036854775.808")) {
            assertEquals("BIND_LOCK_SETTLE", Lock.episode(listOf(stage(1, bad))).error)
        }
        val result = Lock.episode(listOf(stage(1, "0.0001"), stage(2, "9223372036854775.807")))
        assertEquals(mapOf(1 to 1L, 2 to Long.MAX_VALUE), result.locks)
    }

    @Test fun virtualDirectorRequiresWakeAfterMinimum() {
        val schedule = Lock.episode(listOf(stage(2, "1.2501"))).locks
        assertEquals(1251L, schedule[2])
        val revealed = mutableListOf<Int>()
        val sleep = StageSleep(schedule)
        fun tick(): StageSleep.Opening? {
            if (!sleep.canReveal) return null
            val next = revealed.size + 1
            revealed.add(next)
            return sleep.afterItem(next)
        }
        tick()
        val opening = requireNotNull(tick())
        assertFalse(sleep.wake(opening, 100))
        tick()
        assertTrue(sleep.dark(opening, 200))
        assertFalse(sleep.wake(opening, 1450))
        tick()
        assertEquals(listOf(1, 2), revealed)
        assertTrue(sleep.wake(opening, 1451))
        tick()
        assertEquals(listOf(1, 2, 3), revealed)
    }

    @Test fun aLaterLockCannotConsumeAnEarlierWakeOrAnimation() {
        val sleep = StageSleep(Lock.episode(listOf(stage(1), stage(2, "0.001"))).locks)
        val old = requireNotNull(sleep.afterItem(1))
        assertTrue(sleep.dark(old, 0))
        assertTrue(sleep.wake(old, 0))
        val next = requireNotNull(sleep.afterItem(2))
        assertNull(sleep.afterItem(1))
        assertFalse(sleep.dark(old, 10))
        assertFalse(sleep.dark(next, -1))
        assertTrue(sleep.dark(next, 30))
        assertFalse(sleep.dark(next, 60))
        assertFalse(sleep.wake(old, 80))
        assertFalse(sleep.wake(next, 29))
        assertFalse(sleep.canReveal)
        assertTrue(sleep.wake(next, 31))
        assertFalse(sleep.wake(next, 31))
    }

    @Test fun replayRetiresTheOldOpeningAndLongDurationsDoNotWrap() {
        val schedule = Lock.episode(listOf(stage(1, "9223372036854775.807"))).locks
        val old = requireNotNull(StageSleep(schedule).afterItem(1))
        val replay = StageSleep(schedule)
        val opening = requireNotNull(replay.afterItem(1))
        assertFalse(replay.dark(old, 0))
        assertTrue(replay.dark(opening, 1))
        assertFalse(replay.wake(opening, Long.MAX_VALUE))
        assertFalse(replay.canReveal)
    }
}
