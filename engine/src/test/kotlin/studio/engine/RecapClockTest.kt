package studio.engine

import studio.engine.director.Pace
import studio.engine.director.Recap
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** He was away for hours, and a question with eight seconds still stands there. */
internal class RecapClockTest {
    private val pack = ClockStory.pack(listOf(Op.Enter(ClockStory.chat), ClockStory.ask), ClockStory.seconds(FUSE_S))
    private val expired = listOf<Input>(Input.Timeout(ClockStory.QUESTION, ClockStory.LATE))

    /** After hours away he reads first what has happened, and the question stands behind it. */
    @Test
    fun nothingRunsOutBehindTheRecap() {
        away().use { v ->
            v.now(Intent.Resume)
            assertNotNull(v.screen.recap)
            v.advance(WHILE_HE_READS)
            assertEquals(LEFT to null, v.screen.deadline?.run { remainingMs to untilMs })
            assertEquals(emptyList(), v.inputs)
            v.now(Intent.DismissRecap(v.director.state.value.playback))
            v.advance(LEFT - TICK)
            assertEquals(emptyList(), v.inputs)
            v.advance(TICK)
            assertEquals(expired, v.inputs)
        }
    }

    /** A real call for a minute, while the page is open. It is still there, and so is his time. */
    @Test
    fun aMinuteAwayDoesNotTurnThePage() {
        away().use { v ->
            v.now(Intent.Resume, Intent.Pause)
            v.advance(A_MINUTE.toLong())
            v.now(Intent.Resume)
            v.advance(WHILE_HE_READS)
            assertEquals(true, v.screen.recap?.page)
            assertEquals(emptyList(), v.inputs)
            v.now(Intent.DismissRecap(v.director.state.value.playback))
            assertNull(v.screen.recap)
            v.advance(LEFT)
            assertEquals(expired, v.inputs)
        }
    }

    /** No phone has to show a page. The first thing he does is enough, and nothing stands still for ever. */
    @Test
    fun whoGoesOnPlayingHasLeftTheRecap() {
        away().use { v ->
            v.now(Intent.Resume, Intent.Play(Input.Hint(ClockStory.QUESTION)))
            v.advance(LEFT)
            assertEquals(listOf(Input.Hint(ClockStory.QUESTION)) + expired, v.inputs)
        }
    }

    /** An evening in real time does not go by behind the page either, neither its rows nor its end. */
    @Test
    fun theEveningWaitsUntilHeHasRead() {
        val rows = listOf(ClockStory.line("Ten", "21:10"), ClockStory.line("Twenty", "21:20"))
        val evening = ClockStory.evening(rows, ClockStory.stretch("21:20", EVENING_S))
        // He leaves the page, or there was none and he taps.
        for (tap in listOf(null, Intent.Hurry)) {
            ClockStory.session(evening).use { v ->
                v.now(Intent.Unlock(), Intent.Focus(ClockStory.chat))
                repeat(A_MINUTE) { if (v.screen.span == null) v.advance(TICK) }
                v.leaves()
                v.now(Intent.Resume)
                v.advance(WHILE_HE_READS)
                assertEquals(OPENING, v.screen.revealed)
                v.now(tap ?: Intent.DismissRecap(v.director.state.value.playback))
                val back = v.nowMs
                v.advance(EVENING_MS)
                val came = v.timeline().distinctBy { it.state.director.revealed }.map { it.atMs - back }
                assertEquals(listOf(HALF_MS - SPENT, EVENING_MS - SPENT), came.takeLast(rows.size))
            }
        }
    }

    /** His line went by itself, as he wished. That is not yet his hand. */
    @Test
    fun aLineThatSendsItselfHasNotReadTheRecap() {
        val line = Op.Say(ClockStory.me, Body.Text("I will."))
        val pack = ClockStory.pack(listOf(Op.Enter(ClockStory.chat), line, ClockStory.ask), ClockStory.seconds(FUSE_S))
        ClockStory.session(pack).use { v ->
            v.director.setAutoSend(true)
            v.now(Intent.Unlock(), Intent.Focus(ClockStory.chat))
            v.leaves(TICK)
            v.now(Intent.Resume)
            v.advance(WHILE_HE_READS)
            assertEquals(listOf<Input>(Input.Send), v.inputs)
        }
    }

    private fun ClockedSession.leaves(after: Long = SPENT) {
        advance(after)
        now(Intent.Pause)
        advance(Recap.RETURN_AFTER_MS + TICK)
    }

    private fun away(): ClockedSession =
        ClockStory.session(pack).also { v ->
            v.now(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(ClockStory.chat))
            v.leaves()
        }

    private companion object {
        const val TICK = 1L
        const val OPENING = 1
        const val A_MINUTE = 60_000
        const val EVENING_S = 120.0
        const val HALF_MS = 60_000L
        const val EVENING_MS = 120_000L
        const val FUSE_S = 8
        const val SPENT = 3_000L
        const val LEFT = 5_000L
        const val WHILE_HE_READS = 600_000L
    }
}
