package studio.engine

import studio.engine.ClockStory.QUESTION
import studio.engine.ClockStory.ask
import studio.engine.ClockStory.chat
import studio.engine.ClockStory.evening
import studio.engine.ClockStory.line
import studio.engine.ClockStory.seconds
import studio.engine.ClockStory.stretch
import studio.engine.director.Pace
import studio.engine.director.RevealLoop
import studio.engine.vm.Input
import studio.kernel.PlaceId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A story lived again: what he knows goes by, what is new takes its time. */
@Suppress("MagicNumber") // The places of a few operations.
internal class LivedRowsTest {
    private val rows = listOf("One.", "Two, and a little longer.", "Three.", "Four?", "Five.", "Six.").map { line(it) }
    private val story = ClockStory.pack(listOf(Op.Enter(chat)) + rows)

    /** The operations of the first two rows and of the last. */
    private val known = setOf(1, 2, rows.size)

    @Test
    fun whatHeKnowsGoesByAndWhatIsNewTakesItsTime() {
        val calm = gaps(story)
        val quick = gaps(story) { setPace(Pace.FAST) }
        assertTrue(calm.zip(quick).drop(ONE).all { (slow, fast) -> fast < slow })
        assertEquals(calm, gaps(story, setOf(0, rows.size.inc())), "Not his rows, nothing changes")
        val expected = calm.indices.map { if (it.inc() in known) quick[it] else calm[it] }
        assertEquals(expected, gaps(story, known))
        assertEquals(quick, gaps(story, known) { setPace(Pace.FAST) }, "Fast is not made faster")
        assertEquals(gaps(story) { setPace(Pace.INSTANT) }, gaps(story, known) { setPace(Pace.INSTANT) })
    }

    @Test
    fun theScreenSaysHisOwnPaceAllTheWay() {
        ClockedLoop(story, lived = known).use { v ->
            v.rest(LONG)
            assertEquals(rows.size, v.screen.revealed)
            assertEquals(setOf(Pace.NORMAL), v.history.map { it.state.pace }.toSet())
        }
    }

    /** Every row of it is known: her lines and his, a place at the end. So it is the story as it is at the fast pace. */
    private val mine = Op.Say(ClockStory.me, Body.Text("I have told you all of this before."))
    private val whole =
        ClockStory.pack(
            listOf(Op.Enter(chat), rows[0], mine, rows[1], mine, Op.Scene(PlaceId("gate"), emptyList())),
        )
    private val all = whole.ops.indices.toSet()

    /** What stands on the screen at each moment, whatever the pace is called, and what a save after the change would hold. */
    private fun played(
        lived: Set<Int>,
        pace: Pace,
        leg: Int = 0,
        at: Long = 0,
        then: Pace = pace,
    ) = ClockedLoop(whole, lived = lived).use { v ->
        v.now { setPace(pace) }
        var saved = 0L
        repeat(LEGS) { number ->
            if (number > 0) v.play(Input.Send)
            if (number == leg) {
                v.rest(at)
                v.now { setPace(then) }
                saved = v.loop.snapshot().elapsedHoldMs
            }
            v.rest(if (number == leg) LEG - at else LEG)
        }
        v.history.associate { it.atMs to it.state.copy(pace = Pace.FAST) } to saved
    }

    @Test
    fun aStoryHeKnowsByHeartIsTheStoryAtTheFastPaceWhateverHeChooses() {
        val (quick) = played(emptySet(), Pace.FAST)
        assertEquals(
            2,
            quick.values
                .last()
                .receipts.size,
            "Both his lines went out",
        )
        for (leg in 0 until LEGS) {
            val moves = quick.keys.filter { it in LEG * leg..<LEG * leg.inc() }.map { it - LEG * leg }
            for (at in moves.chunked(moves.size / MOMENTS + ONE) { it.first() }) {
                val expected = played(emptySet(), Pace.FAST, leg, at)
                assertEquals(expected, played(all, Pace.NORMAL, leg, at, Pace.FAST), "Faster at $at in $leg")
                assertEquals(expected, played(all, Pace.FAST, leg, at, Pace.NORMAL), "Slower at $at in $leg")
            }
        }
    }

    /** Which words an answer brings depends on what he picks. Its question alone does not say that he knows them. */
    @Test
    fun theLinesOfAnAnswerTakeTheirTime() {
        val outcome = listOf(line("So you came after all."), mine, line("Good."))
        val asked = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), ask), outcome = outcome)
        val answered = { lived: Set<Int>, pace: Pace ->
            ClockedLoop(asked, lived = lived).use { v ->
                v.now { setPace(pace) }
                v.rest(LONG)
                v.play(Input.Choose(QUESTION, 0))
                v.rest(LONG)
                val from = v.history.first { it.state.revealed >= 2 }.atMs
                v.history.filter { it.atMs >= from }.map { it.atMs - from to it.state.revealed }
            }
        }
        val slow = answered(emptySet(), Pace.NORMAL)
        assertEquals(slow, answered(asked.ops.indices.toSet(), Pace.NORMAL))
        assertNotEquals(slow, answered(emptySet(), Pace.FAST))
    }

    /** A change in the middle of a gap: nothing in a row he knows, everything in a new one. */
    @Test
    fun aChangeOfPaceInTheMiddleOfARowHeKnowsChangesNothing() {
        val calm = gaps(story, known)
        for (first in listOf(Pace.NORMAL, Pace.FAST)) {
            ClockedLoop(story, lived = known).use { v ->
                v.now { setPace(first) }
                v.to(TICK)
                v.now { setPace(if (first == Pace.FAST) Pace.NORMAL else Pace.FAST) }
                v.rest(LONG)
                assertEquals(calm[ONE], v.shownAt(ONE.inc()))
            }
        }
    }

    @Test
    fun aQuestionHeHasAnsweredBeforeWaitsAsLongAsHeLikes() {
        val ops = listOf(Op.Enter(chat), line("Tell me."), ask)
        val asked = ClockStory.pack(ops, seconds(FUSE_S))
        val saved = ClockedLoop(asked).asked().dies { rest(TICK) }
        val again = setOf(ops.indexOf(ask))
        for (v in listOf(ClockedLoop(asked, lived = again), ClockedLoop(asked, saved, lived = again))) {
            v.use {
                it.rest(LONG)
                assertNull(it.screen.deadline)
                assertEquals(emptyList(), it.expiries)
                it.play(Input.Choose(QUESTION, 0))
                assertTrue(ClockStory.flags.first() in it.world.flags)
            }
        }
        ClockedLoop(asked, lived = setOf(ONE)).use { v ->
            v.rest(LONG)
            assertEquals(ONE, v.expiries.size, "The line before it is known, the question is new")
        }
    }

    @Test
    fun anEveningHeHasLivedKeepsNoRealTime() {
        val night = evening(listOf(line("Half.", "21:05"), line("Over.", "21:10")), stretch("21:10", CAP_S))
        ClockedLoop(night, lived = setOf(ONE)).use { v ->
            v.to(TICK)
            assertNull(v.screen.span)
            v.rest(LONG)
            assertTrue(v.shownAt(rows.size / 2) < HALF)
        }
        // One he has not lived is kept, also when he knows what comes in it.
        ClockedLoop(night, lived = setOf(2)).use { v ->
            v.to(HALF)
            assertNotNull(v.screen.span)
            assertEquals(HALF, v.shownAt(2))
        }
    }

    @Test
    fun hisOwnLineIsWrittenQuicklyWhenHeHasWrittenItBefore() {
        val pack = ClockStory.pack(listOf(Op.Enter(chat), line("Tell me."), mine))
        val typed = { lived: Set<Int>, pace: Pace ->
            ClockedLoop(pack, lived = lived).use { v ->
                v.now { setPace(pace) }
                v.rest(LONG)
                val ready = v.history.first { it.state.ready != null }.atMs
                ready - v.history.first { it.state.composing != null }.atMs
            }
        }
        val slow = typed(emptySet(), Pace.NORMAL)
        val quick = typed(emptySet(), Pace.FAST)
        assertTrue(quick < slow)
        assertEquals(quick, typed(setOf(2), Pace.NORMAL))
        assertEquals(slow, typed(setOf(ONE), Pace.NORMAL))
    }

    /** How long each row took, from the one before it. */
    private fun gaps(
        pack: EpisodePack,
        lived: Set<Int> = emptySet(),
        before: RevealLoop.() -> Unit = {},
    ): List<Long> =
        ClockedLoop(pack, lived = lived).use { v ->
            v.now(before)
            v.rest(LONG)
            val shown = rows.indices.map { row -> v.history.first { it.state.revealed > row }.atMs }
            shown.mapIndexed { row, at -> at - if (row == 0) 0L else shown[row.dec()] }
        }

    private companion object {
        const val ONE = 1
        const val TICK = 1L
        const val MOMENTS = 20
        const val LEGS = 3
        const val LEG = 30_000L
        const val FUSE_S = 8
        const val LONG = 600_000L
        const val CAP_S = 120.0
        const val HALF = 60_000L
    }
}
