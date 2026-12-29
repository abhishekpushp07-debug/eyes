package studio.engine

import kotlinx.serialization.json.JsonObject
import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.otherChat
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.stretch
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.SpanState
import studio.engine.director.TimePolicy
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Twenty minutes of an evening in two of the player's own. Every time counts from the first row of the stretch. */
internal class SpanRunTest {
    private val evening = evening(listOf(line(LONG, "21:10"), line(LONG, "21:20"), line("Later")))

    @Test
    fun everyItemComesExactlyAtItsMomentHoweverLongTheTypingBefore() {
        ClockedLoop(evening).use { v ->
            v.to(AWAY)
            assertEquals(listOf(HALF, CAP), listOf(v.shownAt(SECOND), v.shownAt(THIRD)))
            val dots = v.history.first { it.state.revealed == FIRST && it.state.typing.isNotEmpty() }
            assertEquals(HALF - TYPING, dots.atMs - v.start)
            val whole = SpanState(CAP, CAP, ClockStory.clock("21:20"), ClockStory.clock("21:00"), v.start + CAP)
            assertEquals(listOf(whole, null), v.spans())
            assertEquals(
                CAP,
                v.history
                    .last { it.state.span != null }
                    .atMs
                    .coerceAtLeast(v.start + CAP) - v.start,
            )
            assertTrue(v.shownAt(FOURTH) > CAP)
        }
    }

    @Test
    fun hurryAndPaceChangeNothing() {
        val story = evening(listOf(line(LONG, "21:10"), line(LONG), line(LONG, "21:20")))
        val steady = ClockedLoop(story).use { v -> v.also { it.to(CAP) }.rows() }
        for (pace in listOf(Pace.NORMAL, Pace.FAST)) {
            ClockedLoop(story).use { v ->
                for (ms in SECOND_MS..<CAP step SECOND_MS) {
                    v.to(ms)
                    v.now {
                        setPace(if (ms < QUARTER) Pace.NORMAL else pace)
                        hurry()
                    }
                }
                v.to(CAP)
                assertEquals(steady, v.rows())
            }
        }
    }

    @Test
    fun tenMinutesAwayAtSecondThirtyLeaveNinety() {
        ClockedLoop(evening).use { v ->
            v.to(QUARTER)
            v.now { pause() }
            assertEquals(CAP - QUARTER to null, v.screen.span?.let { it.remainingMs to it.untilMs })
            v.to(QUARTER + AWAY)
            v.now { resume() }
            assertEquals(CAP - QUARTER, v.screen.span?.remainingMs)
            // Once more, in the middle of the typing. The dots begin again, and the message still comes on time.
            v.to(AWAY + HALF - SECOND_MS)
            assertTrue(v.screen.typing.isNotEmpty())
            v.now { pause() }
            v.to(AWAY + AWAY)
            v.now { resume() }
            v.to(AWAY + AWAY + CAP)
            assertEquals(AWAY + AWAY + SECOND_MS, v.shownAt(SECOND))
            assertEquals(AWAY + AWAY + SECOND_MS + HALF, v.shownAt(THIRD))
        }
    }

    @Test
    fun extendedLastsThreeTimesAsLongAndCanBeChosenInTheMiddle() {
        ClockedLoop(evening).use { v ->
            v.now { setTimePolicy(TimePolicy.Extended) }
            v.to(AWAY)
            assertEquals(listOf(HALF, CAP).map { it * TRIPLE }, listOf(v.shownAt(SECOND), v.shownAt(THIRD)))
        }
        for (change in listOf(QUARTER, HALF - SECOND_MS)) {
            ClockedLoop(evening).use { v ->
                v.to(change)
                v.now { setTimePolicy(TimePolicy.Extended) }
                val span = assertNotNull(v.screen.span)
                assertEquals(CAP * TRIPLE to (CAP - change) * TRIPLE, span.totalMs to span.remainingMs)
                v.to(AWAY)
                assertEquals(change + (HALF - change) * TRIPLE, v.shownAt(SECOND))
                assertEquals(change + (CAP - change) * TRIPLE, v.shownAt(THIRD))
            }
        }
    }

    @Test
    fun aMessageForAChatThatIsNotOpenComesInTimeAndStopsNothing() {
        val story = evening(listOf(Op.Enter(otherChat), line(LONG, "21:10"), Op.Enter(chat), line(LONG, "21:20")))
        ClockedLoop(story).use { v ->
            v.to(HALF)
            assertEquals(SECOND, v.screen.revealed)
            assertTrue(v.screen.notices.any { it.context == otherChat && it.seq == SECOND })
            v.to(CAP)
            assertEquals(listOf(HALF, CAP), listOf(v.shownAt(SECOND), v.shownAt(THIRD)))
            assertTrue(v.history.none { it.state.mode == DirectorMode.WAITING_FOCUS })
        }
    }

    @Test
    fun aQuestionLeftOpenDiesWithTheStretch() {
        for (seen in listOf(true, false)) {
            val place = if (seen) emptyList() else listOf(Op.Enter(otherChat))
            val story = evening(listOf(line(LONG, "21:10")) + place + ask, seconds(LONG_S))
            ClockedLoop(story).use { v ->
                v.to(CAP - TICK)
                val left = CAP - HALF
                assertEquals((left to left).takeIf { seen }, v.screen.deadline?.let { it.totalMs to it.remainingMs })
                assertEquals(seen, v.screen.mode == DirectorMode.IDLE)
                assertEquals(false, v.loop.timedOut(QUESTION))
                v.to(CAP)
                assertEquals(listOf(CAP), v.expiries)
                assertTrue(ClockStory.flags.last() in v.world.flags)
                assertTrue(v.screen.notices.none { it.seq == null })
                assertNull(v.screen.deadline ?: v.screen.span)
                // What follows lies outside. It waits for him in the chat he never opened.
                v.now { focus(if (seen) chat else otherChat) }
                v.to(AWAY)
                assertEquals(DirectorMode.ENDED, v.screen.mode)
                assertEquals(listOf(CAP), v.expiries)
            }
        }
    }

    @Test
    fun aQuestionSeenLateHasOnlyWhatTheStretchHasLeft() {
        val story = evening(listOf(line("Now?", "21:10"), Op.Enter(otherChat), ask), seconds(HALF_S))
        ClockedLoop(story).use { v ->
            v.to(HALF + QUARTER)
            v.now { focus(otherChat) }
            assertEquals(QUARTER to QUARTER, v.screen.deadline?.let { it.totalMs to it.remainingMs })
            v.to(CAP)
            assertEquals(listOf(CAP), v.expiries)
        }
        val quick = evening(listOf(line("Now?", "21:10"), ask, line(LONG, "21:20")), seconds(QUICK_S))
        ClockedLoop(quick).use { v ->
            v.to(AWAY)
            assertEquals(listOf(HALF + QUICK), v.expiries)
            // His answer is the row before it.
            assertEquals(CAP, v.shownAt(FOURTH))
        }
    }

    @Test
    fun underUntimedItWaitsForEverAndTheWorldIsTheSame() {
        val story = evening(listOf(line(LONG, "21:10"), ask, line(LONG, "21:20")), seconds(LONG_S))
        val timed = ClockedLoop(story).use { v -> v.also { it.to(AWAY) }.world }
        ClockedLoop(story).use { v ->
            v.now { setTimePolicy(TimePolicy.Untimed) }
            v.to(AWAY)
            assertTrue(v.shownAt(SECOND) < HALF)
            assertEquals(emptyList(), v.expiries)
            assertEquals(CAP to CAP, v.screen.span?.let { it.totalMs to it.remainingMs })
            assertNull(v.screen.span?.untilMs ?: v.screen.deadline?.untilMs)
            v.play(Input.Timeout(QUESTION))
            v.to(AWAY + AWAY)
            assertNull(v.screen.span)
            assertEquals(DirectorMode.ENDED, v.screen.mode)
            assertEquals(WorldHash.of(timed), WorldHash.of(v.world))
        }
    }

    private fun evening(
        rows: List<Op>,
        question: JsonObject = seconds(null),
    ): EpisodePack = ClockStory.evening(rows, stretch("21:20", CAP_S), question)

    private fun ClockedLoop.spans(): List<SpanState?> =
        history.map { it.state.span }.dropWhile { it == null }.fold(emptyList()) { seen, next ->
            if (seen.isNotEmpty() && seen.last() == next) seen else seen + next
        }

    /** When the dots began and when each row stood there. */
    private fun ClockedLoop.rows(): List<Pair<Long, Int>> =
        history
            .map { it.atMs - start to it.state.revealed + if (it.state.typing.isEmpty()) NONE else TYPING_ROW }
            .distinctBy { it.second }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val FOURTH = 4
        const val TYPING_ROW = 100
        const val TRIPLE = 3
        const val TICK = 1L
        const val SECOND_MS = 1_000L
        const val QUARTER = 30_000L
        const val HALF = 60_000L
        const val CAP = 120_000L
        const val CAP_S = 120.0
        const val QUICK = 8_000L
        const val QUICK_S = 8
        const val HALF_S = 60
        const val LONG_S = 300
        const val AWAY = 600_000L

        /** Longer than anybody may type. */
        const val TYPING = 3_600L
        const val LETTERS = 200
        val LONG = "a".repeat(LETTERS)
    }
}
