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
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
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
        val mine = Op.Say(ClockStory.me, Body.Text("I have told you all of this before."))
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
        const val FUSE_S = 8
        const val LONG = 600_000L
        const val CAP_S = 120.0
        const val HALF = 60_000L
    }
}
