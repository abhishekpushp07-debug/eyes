package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.ClockStory.NOW
import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.otherChat
import studio.engine.ClockStory.stretch
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.vm.Input
import studio.script.model.ir.Op
import studio.testkit.TimedState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a writer can do to an evening, and what may happen in the middle of it. */
internal class SpanEdgeTest {
    private val rows = listOf(line("One", "21:10"), line("Two"), line("Three", "21:20"), line("Four", "21:40"))
    private val whole = stretch("21:20", CAP_S)

    @Test
    fun rowsWithoutATimeFollowAfterTheShortGapAndAreCutToFit() {
        val calm = listOf(line("One", "21:10"), line("Two"), line("Three"), line("Four", "21:20"))
        ClockedLoop(ClockStory.evening(calm, whole)).use { v ->
            v.to(AWAY)
            assertEquals(HALF, v.shownAt(SECOND))
            assertTrue(v.shownAt(THIRD) in HALF + TICK..HALF + SECOND_MS)
            assertTrue(v.shownAt(FOURTH) in v.shownAt(THIRD) + TICK..HALF + MINUTE)
            assertEquals(CAP, v.shownAt(FIFTH))
        }
        // Three long rows in the six seconds of one minute. The time of the last one wins.
        val crowd = List(THIRD) { line(LONG) }
        val full = listOf(line("One", "21:10")) + crowd + line(LONG, "21:11")
        ClockedLoop(ClockStory.evening(full, whole)).use { v ->
            v.to(AWAY)
            assertEquals(HALF + MINUTE, v.shownAt(FIFTH.inc()))
            assertTrue(v.shownAt(THIRD) < HALF + MINUTE)
        }
    }

    @Test
    fun aLateRowComesAtOnceAndTheNextOneOnTime() {
        ClockedLoop(ClockStory.evening(listOf(ask) + rows, whole)).use { v ->
            v.to(HALF + QUARTER)
            v.play(Input.Choose(QUESTION, NOW))
            // The second row is what he said.
            assertEquals(HALF + QUARTER, v.shownAt(THIRD))
            v.to(CAP)
            assertTrue(v.shownAt(FOURTH) < CAP)
            assertEquals(CAP, v.shownAt(FIFTH))
        }
    }

    @Test
    fun noHoldPushesARowAndOneFromAfterTheEndComesWithTheEnd() {
        val held = listOf(line("One", "21:10"), Op.Hold(LONG_HOLD), line("After", "22:00"))
        val stage = mapOf("stage.$SECOND" to JsonObject(mapOf("hold" to JsonPrimitive(LONG_HOLD))))
        ClockedLoop(ClockStory.evening(held, whole, stage = stage)).use { v ->
            v.to(AWAY)
            assertEquals(listOf(HALF, CAP), listOf(v.shownAt(SECOND), v.shownAt(THIRD)))
        }
    }

    @Test
    fun aSlowPhoneIsNeverLaterThanItsLastWakeUp() {
        // Typing, gaps and presence wake it a dozen times. The delays do not add up.
        ClockedLoop(ClockStory.evening(rows, whole), lateMs = SECOND_MS).use { v ->
            v.to(AWAY)
            assertTrue(v.shownAt(SECOND) in HALF..HALF + SECOND_MS)
            assertTrue(v.shownAt(FOURTH) in CAP..CAP + SECOND_MS)
        }
    }

    @Test
    fun aRowOfSeveralBeatsStandsThereInOnePieceWhenItIsDue() {
        val beats = Op.Narrate(listOf("The light goes on.", "Then off.", "Then on."), ClockStory.clock("21:10"))
        ClockedLoop(ClockStory.evening(listOf(beats, line("Three", "21:20")), whole)).use { v ->
            v.to(CAP)
            assertEquals(listOf(HALF, CAP), listOf(v.shownAt(SECOND), v.shownAt(THIRD)))
        }
    }

    /** A forwarded message with a line under it is two rows, and the binding hangs on both. */
    @Test
    fun aMessageOfSeveralRowsOpensOneStretch() {
        val twice = mapOf("stage.$SECOND" to whole)
        ClockedLoop(ClockStory.evening(listOf(line(LONG)) + rows, whole, stage = twice)).use { v ->
            v.to(AWAY)
            assertEquals(CAP, v.shownAt(FIFTH))
        }
    }

    @Test
    fun aChangeToUntimedInTheMiddleOfAWaitGoesOnAtTheUsualPace() {
        ClockedLoop(ClockStory.evening(rows, whole)).use { v ->
            v.to(QUARTER)
            v.now { setTimePolicy(TimePolicy.Untimed) }
            v.to(QUARTER + TEN_SECONDS)
            assertTrue(v.shownAt(FOURTH) < QUARTER + TEN_SECONDS)
            assertNull(v.screen.span, "The row at its end closes the stretch, whoever holds the clock")
        }
        ClockedLoop(ClockStory.evening(rows, whole)).use { v ->
            v.now { setTimePolicy(TimePolicy.Untimed) }
            v.to(TICK)
            v.now { setTimePolicy(TimePolicy.Standard) }
            v.to(CAP + TICK)
            // The millisecond without a clock cost him nothing.
            assertEquals(listOf(HALF + TICK, CAP + TICK), listOf(v.shownAt(SECOND), v.shownAt(FOURTH)))
        }
    }

    @Test
    fun atThePlayersPaceOnlyTheEveningIsShown() {
        val plain = ClockedLoop(ClockStory.pack(evening(), ClockStory.seconds(null))).use { v -> v.played() }
        ClockedLoop(ClockStory.evening(rows, stretch("21:20", null))).use { v ->
            val seen = v.played()
            assertEquals(plain.reveals(), seen.reveals())
            val span = assertNotNull(seen.first { it.state.span != null }.state.span)
            assertEquals(ClockStory.clock("21:00") to ClockStory.clock("21:20"), span.startsAt to span.endsAt)
            assertNull(span.untilMs)
            val last = seen.last { it.state.span != null }
            assertEquals(seen.first { it.state.revealed == FOURTH }.atMs, last.atMs)
        }
        // Nothing reaches its end. The episode does.
        ClockedLoop(ClockStory.evening(rows.take(SECOND), stretch("21:20", null))).use { v ->
            assertNull(
                v
                    .played()
                    .last()
                    .state.span,
            )
        }
    }

    @Test
    fun instantKnowsNoStretch() {
        ClockedLoop(ClockStory.evening(rows, whole)).use { v ->
            v.now { setPace(Pace.INSTANT) }
            v.to(TICK)
            assertEquals(rows.size.inc(), v.screen.revealed)
            assertTrue(v.history.none { it.state.span != null })
        }
        ClockedLoop(ClockStory.evening(rows, whole)).use { v ->
            v.to(QUARTER)
            v.now { setPace(Pace.INSTANT) }
            assertEquals(rows.size.inc() to null, v.screen.revealed to v.screen.span)
        }
    }

    @Test
    fun aStretchOverMidnightAndABrokenOne() {
        val night =
            listOf(Op.Enter(chat), line("Late", "23:50"), line("Later").copy(at = ClockStory.clock("00:10", true)))
        val pack = ClockStory.pack(night, stage = mapOf("stage.1" to stretch("0:10", CAP_S)))
        ClockedLoop(pack).use { v ->
            v.to(CAP)
            assertEquals(CAP, v.shownAt(SECOND))
        }
        for (broken in listOf(stretch("21:00", CAP_S), stretch("later", CAP_S), stretch("21:20", -CAP_S))) {
            ClockedLoop(ClockStory.evening(rows, broken)).use { v ->
                v.to(QUARTER)
                assertEquals(rows.size.inc(), v.screen.revealed)
            }
        }
        ClockedLoop(ClockStory.evening(rows, stretch("21:20", Double.MAX_VALUE))).use { v ->
            v.to(AWAY)
            assertEquals(SECOND.dec(), v.screen.revealed)
        }
    }

    @Test
    fun aLockScreenInsideStopsTheEvening() {
        val broken = listOf(line("One", "21:10"), Op.Lock("Break", false), line("Two", "21:20"))
        ClockedLoop(ClockStory.evening(broken, whole)).use { v ->
            v.to(HALF + TEN_SECONDS)
            assertTrue(v.screen.locked)
            val left = assertNotNull(v.screen.span).remainingMs
            v.to(AWAY)
            assertEquals(left, v.screen.span?.remainingMs)
            v.now { unlock() }
            v.to(AWAY + left)
            assertEquals(AWAY + left, v.shownAt(THIRD))
        }
    }

    @Test
    fun aRestoreWithoutASavedClockGoesOnAtTheUsualPace() {
        val pack = ClockStory.evening(rows, whole)
        val point =
            ClockedLoop(pack).use { v ->
                v.to(QUARTER)
                v.loop.snapshot().copy(clocks = null)
            }
        ClockedLoop(pack, point).use { v ->
            v.to(TEN_SECONDS)
            assertEquals(rows.size.inc(), v.screen.revealed)
            assertTrue(v.history.none { it.state.span != null })
        }
    }

    @Test
    fun outsideAStretchTheStoryWaitsForHisEyesAsAlways() {
        // The row of its last minute still comes by itself. The one behind it is on its way, and stops at the door.
        val last = line("Four", "21:20")
        val behind = line("Five", "21:30")
        for (after in listOf(listOf(last, line("Five")), listOf(last, behind), listOf(behind))) {
            ClockedLoop(ClockStory.evening(listOf(Op.Enter(otherChat)) + after, whole)).use { v ->
                v.to(AWAY)
                assertEquals(DirectorMode.WAITING_FOCUS to after.size, v.screen.mode to v.screen.revealed)
                if (last in after) assertEquals(CAP, v.shownAt(SECOND))
            }
        }
    }

    private fun evening(): List<Op> = listOf(Op.Enter(chat), line("Tonight.", "21:00")) + rows

    private fun ClockedLoop.played(): List<TimedState<DirectorState>> {
        to(AWAY)
        return history
    }

    private fun List<TimedState<DirectorState>>.reveals(): List<Pair<Long, Int>> =
        map { it.atMs to it.state.revealed }.distinctBy { it.second }

    private companion object {
        const val SECOND = 2
        const val THIRD = 3
        const val FOURTH = 4
        const val FIFTH = 5
        const val LONG_HOLD = 90
        const val TICK = 1L
        const val SECOND_MS = 1_000L
        const val MINUTE = 6_000L
        const val TEN_SECONDS = 10_000L
        const val QUARTER = 30_000L
        const val HALF = 60_000L
        const val CAP = 120_000L
        const val CAP_S = 120.0
        const val AWAY = 600_000L
        const val LETTERS = 200
        val LONG = "a".repeat(LETTERS)
    }
}
