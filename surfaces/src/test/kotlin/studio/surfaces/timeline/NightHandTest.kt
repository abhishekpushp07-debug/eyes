package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class NightHandTest {
    private val view = NightView(NightSamples.three)
    private val board = TouchedBoard(view)

    @Test
    fun aTouchGrowsABracketWithATickAtEachEndAndLiftingKeepsIt() =
        board.play {
            touch(MotionEvent.ACTION_DOWN, silent)
            assertNotNull(view.marks.silence)
            pass(GROWN)
            assertEquals(ENDS to true, ticks to view.marks.pressed)
            touch(MotionEvent.ACTION_UP, silent)
            assertEquals(
                HALF_AN_HOUR,
                view.marks.silence
                    ?.gap
                    ?.minutes,
            )
            assertTrue(!view.marks.pressed)
        }

    @Test
    fun aTouchThatIsTakenAwayLeavesNoFingerAndNoBracketBehind() =
        board.play {
            touch(MotionEvent.ACTION_DOWN, silent)
            assertTrue(view.marks.pressed)
            touch(MotionEvent.ACTION_CANCEL, silent)
            assertNull(view.marks.silence)
            assertTrue(!view.marks.pressed)

            touch(MotionEvent.ACTION_DOWN, silent)
            assertNotNull(view.marks.silence)
            open = false
            pass(GROWN)
            assertNull(view.marks.silence)
            assertTrue(!view.marks.pressed)
        }

    @Test
    fun aSlowThumbOnInkMovesTheNightInsteadOfDrawing() =
        board.play {
            view.look(axis.step(START, nearer = true))
            val top = axis.top
            val ink =
                view.plan.lanes
                    .first()
                    .things[STAY]
            val y = axis.y(ink.from + A_LITTLE).toFloat()
            val down = SystemClock.uptimeMillis()
            touch(MotionEvent.ACTION_DOWN, y, down)
            pass(REST)
            for (step in FIRST..STEPS) touch(MotionEvent.ACTION_MOVE, y - step * STEP, down)
            touch(MotionEvent.ACTION_UP, y - STEPS * STEP, down)
            assertNull(view.marks.silence)
            assertTrue(axis.top > top)
        }

    /** Between 21:10 and 21:40 while the whole night is on the screen. */
    private val silent get() = board.axis.y(minuteOf("21:22").minutes).toFloat()

    private companion object {
        const val FIRST = 1
        const val STAY = 2
        const val ENDS = 2
        const val HALF_AN_HOUR = 30
        const val START = 0.0
        const val A_LITTLE = 5.0
        const val STEPS = 8
        const val STEP = 12f
        const val REST = 100L
        const val GROWN = 200L
    }
}
