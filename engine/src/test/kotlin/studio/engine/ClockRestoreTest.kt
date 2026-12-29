package studio.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.ClockStory.LATE
import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.evening
import studio.engine.ClockStory.line
import studio.engine.ClockStory.otherChat
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.stretch
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.Gate
import studio.engine.director.TimePolicy
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is left of a clock is on the disk, to a third of a millisecond, whatever stood around it. */
internal class ClockRestoreTest {
    private val pack = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), seconds(FUSE_S))

    /** In a stretch the rows come wherever he is. The question waits for his eyes, and dies with the stretch. */
    @Test
    fun aQuestionHeHasNotSeenIsNoClockYet() {
        val night = evening(listOf(line("Well?", "21:01"), ask), stretch("21:10", CAP_S), seconds(FUSE_S))
        val elsewhere = { saved: DirectorSnapshot -> ClockedLoop(night, saved, LATE_MS, otherChat) }
        val saved =
            ClockedLoop(night, lateMs = LATE_MS).dies {
                to(TICK)
                now { focus(otherChat) }
                to(EARLY)
            }
        assertEquals(DirectorMode.WAITING_FOCUS, elsewhere(saved).use { it.screen.mode })
        assertNull(saved.clocks?.question)
        elsewhere(saved).use { v ->
            assertNull(v.screen.deadline)
            v.now { focus(chat) }
            assertEquals(FUSE, v.screen.deadline?.remainingMs)
        }
        // The phone sleeps over the end by a few milliseconds, and in these it dies.
        val over = elsewhere(saved).dies { rest(CAP - EARLY) }
        assertEquals(listOf(NOTHING, NOTHING), over.clocks?.let { listOf(it.questionMs, it.stretchMs) })
        elsewhere(over).use { assertEquals(ONCE, it.expiries.size) }
    }

    @Test
    fun aQuestionHeHasSeenRunsOnWhereverHeLooks() {
        val saved = ClockedLoop(pack).asked().dies { rest(FUSE - LEFT) }
        ClockedLoop(pack, saved.copy(focus = otherChat), focus = otherChat).use { v ->
            assertEquals(DirectorMode.WAITING_FOCUS to LEFT, v.screen.mode to v.screen.deadline?.remainingMs)
            v.rest(LEFT)
            assertEquals(ONCE, v.expiries.size)
        }
    }

    @Test
    fun nothingRunsBehindARecapOrAGate() {
        val saved = ClockedLoop(pack).asked().dies { rest(FUSE - LEFT) }
        ClockedLoop(pack, saved, recap = true).use { v ->
            v.rest(AWAY)
            assertEquals(LEFT to null, v.screen.deadline?.let { it.remainingMs to it.untilMs })
            v.now { dismissRecap() }
            v.rest(LEFT - TICK)
            assertEquals(emptyList(), v.expiries)
            v.rest(TICK)
            assertEquals(ONCE, v.expiries.size)
        }
        val over = saved.copy(clocks = saved.clocks?.copy(questionMs = NOTHING), gate = Gate(Long.MAX_VALUE, "later"))
        ClockedLoop(pack, over).use { v ->
            v.rest(AWAY)
            assertEquals(emptyList(), v.expiries)
            v.now { clearGate() }
            assertEquals(ONCE, v.expiries.size)
        }
    }

    @Test
    fun anUpdateMayChangeTheClockOfAnOpenQuestion() {
        val saved = ClockedLoop(pack).asked().dies { rest(FUSE - LEFT) }
        val ops = listOf(Op.Enter(chat), line("Tell me."), ask)
        ClockedLoop(ClockStory.pack(ops, seconds(null)), saved).use { v ->
            v.rest(AWAY)
            assertNull(v.screen.deadline)
            assertEquals(emptyList(), v.expiries)
        }
        val six = ClockStory.clock("06:00")
        val named = JsonObject(seconds(FUSE_S) + ("closesAt" to JsonPrimitive(six.epochMinute)))
        ClockedLoop(ClockStory.pack(ops, named), saved).use { v ->
            assertEquals(six to LEFT, v.screen.deadline?.let { it.closesAt to it.remainingMs })
        }
    }

    @Test
    fun fiftyRestartsUnderAnyPolicyCostNothing() {
        for (policy in listOf(TimePolicy.Standard, TimePolicy.Extended)) {
            var point = ClockedLoop(pack).asked().dies { now { setTimePolicy(policy) } }
            repeat(RESTARTS) {
                point =
                    ClockedLoop(pack, point).dies {
                        now { setTimePolicy(policy) }
                        rest(ODD)
                    }
            }
            ClockedLoop(pack, point).use { v ->
                v.now { setTimePolicy(policy) }
                val full = if (policy == TimePolicy.Extended) FUSE * EXTENDED else FUSE
                assertEquals(full - RESTARTS * ODD, v.screen.deadline?.remainingMs, policy.name)
            }
        }
    }

    /** The clock was at zero, and the phone died before the story heard of it. */
    @Test
    fun aQuestionThatRanOutUnheardSaysSoAsSoonAsItIsBack() {
        val saved = ClockedLoop(pack).asked().dies { rest(FUSE - TICK) }
        val over = saved.copy(clocks = saved.clocks?.copy(questionMs = NOTHING))
        for (looking in listOf(chat, otherChat)) {
            ClockedLoop(pack, over.copy(focus = looking), focus = looking).use { v ->
                assertEquals(ONCE, v.expiries.size)
                assertTrue(ClockStory.flags[LATE] in v.world.flags)
                assertNull(v.screen.deadline)
                assertTrue(
                    v.screen.notices.none { it.preview.isEmpty() },
                    "Nobody is called to a question that is gone",
                )
                v.rest(AWAY)
                assertEquals(ONCE, v.expiries.size)
                assertNull(v.loop.snapshot().clocks)
            }
        }
    }

    @Test
    fun aStretchGoesOnWhereItWas() {
        val rows = listOf(line("Half.", "21:05"), line("Over.", "21:10"), ask)
        val night = evening(rows, stretch("21:10", CAP_S), seconds(FUSE_S))
        val saved = ClockedLoop(night).dies { to(EARLY) }
        val nine = ClockStory.clock("21:00").epochMinute
        val left = (CAP - EARLY) * EXTENDED
        val kept = DirectorSnapshot.Clocks(null, NOTHING, NOTHING, nine, nine + EVENING, left, CAP * EXTENDED)
        assertEquals(kept, saved.clocks)
        ClockedLoop(night, saved).use { v ->
            assertEquals(CAP - EARLY, v.screen.span?.remainingMs)
            v.rest(HALF - EARLY - TICK)
            assertEquals(FIRST, v.screen.revealed)
            v.rest(TICK)
            assertEquals(SECOND, v.screen.revealed)
            v.rest(HALF - TICK)
            assertEquals(SECOND, v.screen.revealed)
            v.rest(TICK)
            assertEquals(LAST, v.screen.revealed)
        }
    }

    /** The policy may change at any moment, also in the save. What is due later stays due at its minute. */
    @Test
    fun aStretchThatWasStoppedInBetweenIsExactAfterwards() {
        val night = evening(listOf(line("Over.", "21:10")), stretch("21:10", CAP_S))
        ClockedLoop(night).use { v ->
            v.to(EARLY)
            repeat(RESTARTS) { listOf(TimePolicy.Untimed, TimePolicy.Standard).forEach { v.now { setTimePolicy(it) } } }
            v.now { setTimePolicy(TimePolicy.Extended) }
            v.rest(EXTENDED * ODD)
            v.now { setTimePolicy(TimePolicy.Standard) }
            assertEquals(CAP - EARLY - ODD, v.screen.span?.remainingMs)
            v.rest(CAP - EARLY - ODD - TICK)
            assertEquals(FIRST, v.screen.revealed)
            v.rest(TICK)
            assertEquals(SECOND, v.screen.revealed)
        }
    }

    @Test
    fun aQuestionThatDiesWithTheStretchKeepsItsShorterTime() {
        val night = evening(listOf(line("Well?", "21:09"), ask), stretch("21:10", CAP_S), seconds(CAP_S.toInt()))
        val short = CAP / EVENING
        val saved = ClockedLoop(night).dies { to(CAP - LEFT) }
        ClockedLoop(night, saved).use { v ->
            assertEquals(short to LEFT, v.screen.deadline?.let { it.totalMs to it.remainingMs })
            v.rest(LEFT - TICK)
            assertEquals(emptyList(), v.expiries)
            v.rest(TICK)
            assertEquals(ONCE, v.expiries.size)
        }
    }

    @Test
    fun anEveningAtHisOwnPaceIsStillThatEvening() {
        val night = evening(listOf(line("Later.", "21:05"), ask), stretch("21:10", null))
        val saved = ClockedLoop(night).dies { to(TICK) }
        ClockedLoop(night, saved).use { v ->
            val span = assertNotNull(v.screen.span)
            assertEquals(NOTHING to ClockStory.clock("21:10"), span.totalMs to span.endsAt)
            v.rest(AWAY)
            assertEquals(ClockStory.clock("21:00"), v.screen.span?.startsAt)
        }
    }

    @Test
    fun aDamagedSaveGivesNoTimeAndTakesNoStory() {
        val saved = ClockedLoop(pack).asked().dies()
        val broken =
            listOf(
                DirectorSnapshot.Clocks(QUESTION, Long.MAX_VALUE, FUSE * EXTENDED),
                DirectorSnapshot.Clocks(QUESTION, FUSE, FUSE, Long.MAX_VALUE, Long.MIN_VALUE, FUSE, FUSE),
                DirectorSnapshot.Clocks(QUESTION, -FUSE, -FUSE, AWAY, AWAY, FUSE, FUSE),
                DirectorSnapshot.Clocks(QUESTION.inc(), TICK, TICK),
            )
        val left = broken.map { ClockedLoop(pack, saved.copy(clocks = it)).use { v -> v.screen.deadline?.remainingMs } }
        assertEquals(listOf(FUSE, FUSE / EXTENDED, null, FUSE), left)
        val night = evening(listOf(line("Later.", "21:05")), stretch("21:10", CAP_S))
        val point = ClockedLoop(night).dies { to(TICK) }
        val nowhere = point.copy(clocks = point.clocks?.let { it.copy(stretchEnd = checkNotNull(it.stretch)) })
        ClockedLoop(night, nowhere).use { v ->
            assertNull(v.screen.span)
            v.rest(AWAY)
            assertEquals(SECOND, v.screen.revealed)
        }
    }

    private companion object {
        const val NOTHING = 0L
        const val TICK = 1L
        const val ONCE = 1
        const val EXTENDED = 3L
        const val FUSE_S = 8
        const val FUSE = 8_000L
        const val LEFT = 3_000L
        const val ODD = 7L
        const val RESTARTS = 50
        const val AWAY = 600_000L
        const val LATE_MS = 50L
        const val CAP_S = 120.0
        const val CAP = 120_000L
        const val EARLY = 30_000L
        const val EVENING = 10L
        const val FIRST = 1
        const val SECOND = 2
        const val LAST = 3
        const val HALF = 60_000L
    }
}
