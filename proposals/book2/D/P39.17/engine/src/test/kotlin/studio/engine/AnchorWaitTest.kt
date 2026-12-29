package studio.engine

import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import kotlin.test.*
import studio.engine.director.AnchorWait
import studio.engine.director.AnchorWait.Answer
import studio.engine.director.AnchorWait.Visit
import studio.engine.director.GateControl
import studio.engine.director.GateControl.Result

class AnchorWaitTest {
    private fun at(time: String) = Instant.parse("2026-04-${time}Z").toEpochMilli()
    private val due = at("01T23:40:00")
    private var now = at("01T15:00:00")
    private var selected: Visit? = null
    private var ready = true
    private val replay = mutableListOf<Byte>()
    private var world = 1
    private var fail = false
    private val wait = AnchorWait(
        17, AnchorWait.Anchor(6, 1420, 7), { selected }, { now }, { ZoneId.of("UTC") },
        { start, end, current -> minOf(end, current + (end - start)) }, { ready },
    ) {
        replay.add(6)
        world = 31 * world + replay.last()
        if (fail) error("lost reply")
    }
    private val visit = Visit(wait).also { selected = it }
    private fun offer() = wait.reach(visit, 6, live = true, storyHours = true)
    private fun choose() {
        assertEquals(Result.Waiting, offer())
        assertEquals(1420, wait.offer?.minute)
        assertNull(wait.record)
        assertEquals(Result.Waiting, wait.answer(visit, Answer.Wait))
        assertNull(wait.offer)
    }

    @Test fun sameNightBlocksBeforeTheLineUntilTheExactMillisecond() {
        choose()
        assertEquals(GateControl.SetGate(due, GateControl.Reason.StoryHour), wait.saved?.gate)
        assertEquals(AnchorWait.Record(17, 7, due), wait.record)
        assertEquals(Result.Held, wait.answer(visit, Answer.Now))
        now = due - 1
        assertEquals(Result.Waiting, wait.resume(visit))
        assertTrue(replay.isEmpty())
        now++
        assertEquals(Result.Released, wait.resume(visit))
        assertNull(wait.record)
        assertEquals(listOf<Byte>(6), replay)
    }

    @Test fun graceIncludesThirtyMinutesAcrossMidnightAndIsCheckedAgainAtAnswer() {
        for (delta in listOf(0L, 600000L, 1800000L)) {
            val run = AnchorWaitTest()
            run.now = due + delta
            assertEquals(Result.Released, run.offer())
            assertNull(run.wait.offer)
        }
        assertEquals(Result.Waiting, offer())
        now = due + 1
        assertEquals(Result.Released, wait.answer(visit, Answer.Wait))
        assertNull(wait.record)
    }

    @Test fun laterThanGraceUsesTheNextNight() {
        now = due + 1800001
        choose()
        assertEquals(at("02T23:40:00"), wait.record?.untilEpochMs)
    }

    @Test fun closingOrRestoringAnUnansweredOfferNeverSetsAGate() {
        for (close in listOf(false, true)) {
            val run = AnchorWaitTest()
            run.offer()
            if (close) run.wait.close(run.visit)
            assertNull(run.wait.saved?.gate)
            assertTrue(run.replay.isEmpty())
            val fresh = Visit(run.wait).also { run.selected = it }
            assertEquals(Result.Held, run.wait.answer(run.visit, Answer.Wait))
            assertEquals(Result.Released, run.wait.resume(fresh))
            assertEquals(Result.Held, run.wait.resume(fresh))
            assertNull(run.wait.record)
        }
    }

    @Test fun disabledModesAndWrongLinesNeverPublishAnOffer() {
        for ((live, hours) in listOf(true to false, false to true, false to false)) {
            val run = AnchorWaitTest()
            assertEquals(Result.Held, run.wait.reach(run.visit, 5, live, hours))
            assertEquals(Result.Released, run.wait.reach(run.visit, 6, live, hours))
            assertNull(run.wait.offer)
        }
    }

    @Test fun originalIntervalAndSpendSurviveBothRestoredCopies() {
        choose()
        val copies = List(2) { assertNotNull(wait.saved).copy() }
        now -= 3600000
        assertEquals(Result.Waiting, wait.resume(visit))
        assertEquals(due - 3600000, wait.record?.untilEpochMs)
        now += 3600000
        selected = null
        assertEquals(Result.Held, wait.resume(visit, GateControl.OpenNow))
        for ((index, copy) in copies.withIndex()) {
            assertEquals(due, copy.gate?.untilEpochMs)
            val fresh = Visit(wait).also { selected = it }
            assertEquals(Result.Held, wait.resume(visit, GateControl.OpenNow))
            assertEquals(Result.Held, wait.reach(fresh, 6, true, true))
            if (index == 0) assertEquals(due - 3600000, wait.record?.untilEpochMs)
            val expected = if (index == 0) Result.Released else Result.Held
            assertEquals(expected, wait.resume(fresh, GateControl.OpenNow))
        }
        assertEquals(1, replay.size)
    }

    @Test fun missingEligibilityKeepsTheExitFreeAndAnAmbiguousRevealIsSpent() {
        choose()
        ready = false
        assertEquals(Result.Held, wait.resume(visit, GateControl.OpenNow))
        assertNull(wait.record)
        ready = true
        fail = true
        assertFailsWith<IllegalStateException> { wait.resume(visit) }
        val fresh = Visit(wait).also { selected = it }
        assertEquals(Result.Held, wait.resume(fresh))
        assertEquals(1, replay.size)
    }

    @Test fun syntheticWorldHashAndReplayAgreeForEitherAnswer() {
        choose()
        now = due
        assertEquals(Result.Released, wait.resume(visit))
        val other = AnchorWaitTest()
        other.offer()
        assertEquals(Result.Released, other.wait.answer(other.visit, Answer.Now))
        fun hash(value: Int) = MessageDigest.getInstance("SHA-256").digest(value.toString().toByteArray())
        assertEquals(37, world)
        assertContentEquals(hash(world), hash(other.world))
        assertEquals(replay, other.replay)
    }
}
