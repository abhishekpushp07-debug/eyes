package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.ClockStory.LATE
import studio.engine.ClockStory.NOW
import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.line
import studio.engine.ClockStory.otherChat
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.stretch
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Twenty story minutes in twenty seconds: one second for a minute. */
internal class StretchAttackTest {
    private fun evening(
        vararg rows: Op,
        question: JsonObject = seconds(LONG_S),
    ): EpisodePack = ClockStory.evening(rows.toList(), stretch("21:20", TWENTY_S), question)

    @Test
    fun aQuestionInTheLastSecondHasThatSecondAndNotMore() {
        val story = evening(line("Now!", "21:19"), ask)
        for (policy in listOf(TimePolicy.Standard, TimePolicy.Extended)) {
            val scale = if (policy == TimePolicy.Extended) TRIPLE else ONE
            ClockedLoop(story).use { v ->
                v.now { setTimePolicy(policy) }
                v.to(END * scale - TICK)
                assertEquals(SECOND * scale to TICK, v.left())
                assertFalse(v.loop.timedOut(QUESTION))
                v.to(END * scale)
                assertEquals(listOf(END * scale), v.expiries)
            }
        }
    }

    @Test
    fun aTapInTheMillisecondInWhichTheStretchEndsIsTooLate() {
        val story = evening(line("Now!", "21:10"), ask)
        for (late in listOf(false, true)) {
            opened(story).use { v ->
                v.advance(if (late) END else END - TICK)
                v.now(Intent.Play(Input.Choose(QUESTION, NOW)))
                val answer = if (late) Input.Timeout(QUESTION, LATE) else Input.Choose(QUESTION, NOW)
                assertEquals(listOf<Input>(answer), v.inputs)
            }
        }
    }

    @Test
    fun theLastRowComesByItselfAlsoBehindAQuestionThatDiesWithTheStretch() {
        val story = evening(line("Now?", "21:10"), ask, Op.Enter(otherChat), line("Too late.", "21:20"), line("After."))
        for (answered in listOf(true, false)) {
            ClockedLoop(story).use { v ->
                v.to(END - TICK)
                if (answered) v.play(Input.Choose(QUESTION, NOW))
                v.to(END)
                // His answer is the third row, and hers is the fourth.
                assertEquals(FOURTH, v.screen.revealed, "Answered $answered")
                v.to(AWAY)
                assertEquals(DirectorMode.WAITING_FOCUS to FOURTH, v.screen.mode to v.screen.revealed)
            }
        }
    }

    @Test
    fun aPauseAfterAChangeOfPolicyKeepsTheMomentOfTheRow() {
        val story = evening(line(LONG, "21:10"), line(LONG, "21:20"))
        ClockedLoop(story).use { v ->
            val dots = HALF - TYPING + SECOND
            v.to(dots)
            assertTrue(v.screen.typing.isNotEmpty())
            v.now { setTimePolicy(TimePolicy.Extended) }
            v.now { pause() }
            v.now { resume() }
            v.to(AWAY)
            assertEquals(dots + (HALF - dots) * TRIPLE, v.shownAt(SECOND_ROW))
            assertEquals(dots + (END - dots) * TRIPLE, v.shownAt(SECOND_ROW.inc()))
        }
    }

    @Test
    fun realTimeThatComesBackDoesNotWaitForHisEyes() {
        val story = evening(Op.Enter(otherChat), line("One", "21:10"), Op.Enter(chat), line("Two", "21:20"))
        ClockedLoop(story).use { v ->
            v.now { setTimePolicy(TimePolicy.Untimed) }
            v.to(HALF)
            assertEquals(DirectorMode.WAITING_FOCUS, v.screen.mode)
            v.now { setTimePolicy(TimePolicy.Standard) }
            v.to(HALF + END)
            assertEquals(SECOND_ROW.inc(), v.screen.revealed)
            assertEquals(HALF + END, v.shownAt(SECOND_ROW.inc()))
        }
    }

    @Test
    fun realTimeThatComesBackDuringAPauseDoesNotWaitEither() {
        val story = evening(Op.Enter(otherChat), line("One", "21:10"))
        ClockedLoop(story).use { v ->
            v.now { setTimePolicy(TimePolicy.Untimed) }
            v.to(HALF)
            v.now { pause() }
            v.now { setTimePolicy(TimePolicy.Standard) }
            v.now { resume() }
            v.to(HALF + HALF)
            assertEquals(HALF + HALF, v.shownAt(SECOND_ROW))
            assertNull(v.screen.nudge)
        }
    }

    @Test
    fun noPaceMovesARowWithoutATimeBehindAHold() {
        val hold = Op.Hold(HOLD_S)
        val stage = mapOf("stage.$HOLD_AT" to JsonObject(mapOf("hold" to JsonPrimitive(HOLD_S))))
        val rows = listOf(line("One", "21:05"), hold, line("Two"), line("Three", "21:20"))
        val moments =
            listOf(Pace.NORMAL, Pace.FAST).map { pace ->
                ClockedLoop(ClockStory.evening(rows, stretch("21:20", TWENTY_S), stage = stage)).use { v ->
                    v.to(TICK)
                    v.now { setPace(pace) }
                    v.to(AWAY)
                    v.shownAt(SECOND_ROW.inc())
                }
            }
        assertEquals(moments.first(), moments.last())
    }

    @Test
    fun aHintInTheLastSecondGivesNoTime() {
        val story = evening(line("Now?", "21:10"), ask)
        opened(story).use { v ->
            v.advance(END - SECOND)
            v.now(Intent.Play(Input.Hint(QUESTION)))
            v.advance(SECOND - TICK)
            assertEquals(listOf<Input>(Input.Hint(QUESTION)), v.inputs)
            v.advance(TICK)
            assertEquals(listOf(Input.Hint(QUESTION), Input.Timeout(QUESTION, LATE)), v.inputs)
        }
    }

    @Test
    fun aPolicyChosenOnTheLockScreenCountsFromTheUnlock() {
        val story = evening(line("One", "21:10"), Op.Lock("Break", false), line("Two", "21:20"))
        ClockedLoop(story).use { v ->
            v.to(TICK)
            while (v.screen.lockText == null) v.to(v.nowMs + TICK)
            val at = v.nowMs
            for (policy in listOf(TimePolicy.Untimed, TimePolicy.Standard, TimePolicy.Extended)) {
                v.now { setTimePolicy(policy) }
                v.to(v.nowMs + SECOND)
                assertNull(v.screen.span?.untilMs)
            }
            val open = v.nowMs
            v.now { unlock() }
            v.to(AWAY)
            assertEquals(open + (END - at) * TRIPLE, v.shownAt(SECOND_ROW.inc()))
        }
    }

    @Test
    fun instantInsideAStretchLeavesTheQuestionItsOwnTimeAndNoGhost() {
        val story = evening(line("Now?", "21:10"), ask, line("After", "21:20"), question = seconds(FIVE_S))
        ClockedLoop(story).use { v ->
            v.to(HALF + SECOND)
            v.now { setPace(Pace.INSTANT) }
            assertNull(v.screen.span)
            v.now { setPace(Pace.NORMAL) }
            v.to(HALF + FIVE - TICK)
            assertEquals(emptyList(), v.expiries)
            v.to(AWAY)
            assertEquals(listOf(HALF + FIVE), v.expiries)
            assertTrue(v.history.none { it.state.span != null && it.atMs - v.start > HALF + SECOND })
        }
    }

    @Test
    fun aRewindTakesEveryClockWithItAlsoInTheMillisecondOfTheExpiry() {
        val story = evening(line("Now?", "21:10"), ask)
        opened(story).use { v ->
            v.advance(END - TICK)
            v.now(Intent.View(ViewState(route = "title")))
            v.after(TICK) { v.director.intent(Intent.RestartEpisode) }
            v.advance(TICK)
            assertEquals(emptyList(), v.inputs)
            assertNull(v.screen.deadline ?: v.screen.span)
            v.advance(END - TICK)
            assertEquals(emptyList(), v.inputs)
        }
    }

    /** A session at the moment in which the first row opens the stretch. */
    private fun opened(story: EpisodePack): ClockedSession =
        ClockStory.session(story).also { v ->
            v.now(Intent.Unlock(), Intent.Focus(chat))
            while (v.screen.revealed == NONE) v.advance(TICK)
        }

    /** The time of the question, and what is left of it now. */
    private fun ClockedLoop.left(): Pair<Long, Long>? =
        screen.deadline?.let { it.totalMs to checkNotNull(it.untilMs) - nowMs - start }

    private companion object {
        const val NONE = 0
        const val SECOND_ROW = 2
        const val HOLD_AT = 3
        const val HOLD_S = 2
        const val FOURTH = 4
        const val ONE = 1L
        const val TRIPLE = 3L
        const val TICK = 1L
        const val SECOND = 1_000L
        const val FIVE = 5_000L
        const val FIVE_S = 5
        const val HALF = 10_000L
        const val END = 20_000L
        const val TWENTY_S = 20.0
        const val LONG_S = 300
        const val AWAY = 600_000L
        const val TYPING = 3_600L
        const val LETTERS = 200
        val LONG = "a".repeat(LETTERS)
    }
}
