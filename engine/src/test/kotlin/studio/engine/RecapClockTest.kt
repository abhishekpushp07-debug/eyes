package studio.engine

import studio.engine.director.Pace
import studio.engine.director.Recap
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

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

    /** No phone has to show a page. The first thing he does is enough, and nothing stands still for ever. */
    @Test
    fun whoGoesOnPlayingHasLeftTheRecap() {
        away().use { v ->
            v.now(Intent.Resume, Intent.Play(Input.Hint(ClockStory.QUESTION)))
            v.advance(LEFT)
            assertEquals(listOf(Input.Hint(ClockStory.QUESTION)) + expired, v.inputs)
        }
    }

    private fun away(): ClockedSession =
        ClockStory.session(pack).also { v ->
            v.now(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(ClockStory.chat))
            v.advance(SPENT)
            v.now(Intent.Pause)
            v.advance(Recap.RETURN_AFTER_MS + TICK)
        }

    private companion object {
        const val TICK = 1L
        const val FUSE_S = 8
        const val SPENT = 3_000L
        const val LEFT = 5_000L
        const val WHILE_HE_READS = 600_000L
    }
}
