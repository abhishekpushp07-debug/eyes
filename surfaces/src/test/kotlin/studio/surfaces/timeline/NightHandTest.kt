package studio.surfaces.timeline

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Real touches of the phone on the real board. At this size one px is one dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class NightHandTest {
    private val frames = ViewFrames()
    private val view = NightView(NightSamples.three)
    private var desk: NightDesk? = null
    private var open by mutableStateOf(true)
    private var ticks = NONE

    @Test
    fun aTouchGrowsABracketWithATickAtEachEndAndLiftingKeepsIt() =
        board { host ->
            host.touch(MotionEvent.ACTION_DOWN, silent)
            assertNotNull(view.marks.silence)
            frames.advance(GROWN)
            assertEquals(ENDS to true, ticks to view.marks.pressed)
            host.touch(MotionEvent.ACTION_UP, silent)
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
        board { host ->
            host.touch(MotionEvent.ACTION_DOWN, silent)
            assertTrue(view.marks.pressed)
            host.touch(MotionEvent.ACTION_CANCEL, silent)
            assertNull(view.marks.silence)
            assertTrue(!view.marks.pressed)

            host.touch(MotionEvent.ACTION_DOWN, silent)
            assertNotNull(view.marks.silence)
            open = false
            frames.advance(GROWN)
            assertNull(view.marks.silence)
            assertTrue(!view.marks.pressed)
        }

    @Test
    fun aSlowThumbOnInkMovesTheNightInsteadOfDrawing() =
        board { host ->
            view.look(checkNotNull(view.axis).step(START, nearer = true))
            val top = checkNotNull(view.axis).top
            val ink =
                view.plan.lanes
                    .first()
                    .things[STAY]
            val y = checkNotNull(view.axis).y(ink.from + A_LITTLE).toFloat()
            val down = SystemClock.uptimeMillis()
            host.touch(MotionEvent.ACTION_DOWN, y, down)
            frames.advance(REST)
            for (step in FIRST..STEPS) host.touch(MotionEvent.ACTION_MOVE, y - step * STEP, down)
            host.touch(MotionEvent.ACTION_UP, y - STEPS * STEP, down)
            assertNull(view.marks.silence)
            assertTrue(checkNotNull(view.axis).top > top)
        }

    private fun board(play: (ComposeView) -> Unit) =
        frames.mount { host ->
            host.setContent {
                StudioTheme {
                    CompositionLocalProvider(LocalHapticPlayer provides { ticks++ }) {
                        if (open) nightBoard(view, Modifier.fillMaxSize()) { desk = it }
                    }
                }
            }
            frames.advance(GROWN)
            (host.getChildAt(NONE) as RootForTest).measureAndLayoutForTest()
            frames.advance(GROWN)
            play(host)
        }

    /** On the first thread, [y] dp under the names. */
    private fun ComposeView.touch(
        type: Int,
        y: Float,
        down: Long = SystemClock.uptimeMillis(),
    ) {
        val x = checkNotNull(desk).columns.thread(NONE).toFloat()
        val names = height - checkNotNull(view.axis).reach.height.toFloat()
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), type, x, names + y, NONE)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        frames.advance(FRAME)
    }

    /** Between 21:10 and 21:40 while the whole night is on the screen. */
    private val silent get() = checkNotNull(view.axis).y(minuteOf("21:22").minutes).toFloat()

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val STAY = 2
        const val ENDS = 2
        const val HALF_AN_HOUR = 30
        const val START = 0.0
        const val A_LITTLE = 5.0
        const val STEPS = 8
        const val STEP = 12f
        const val FRAME = 16L
        const val REST = 200L
        const val GROWN = 400L
    }
}
