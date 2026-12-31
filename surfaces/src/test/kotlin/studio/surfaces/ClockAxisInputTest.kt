package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.vm.Input
import studio.kernel.StoryClock
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Target
import studio.surfaces.clock.AxisViewport
import studio.surfaces.clock.ClockAction
import studio.surfaces.clock.ClockAnswers
import studio.surfaces.clock.ClockStyle
import studio.surfaces.clock.clockGestures
import studio.surfaces.clock.clockPanel
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class ClockAxisInputTest {
    private val frames = ViewFrames()

    @Test
    fun aFlingKeepsMovingUntilTheNextPressWhichUsesItsActualPosition() {
        ClockFixture(Target.Time(FROM, TO)).use { run ->
            val page = checkNotNull(run.open(run.info, ClockAnswers(intervals = true)))
            val action = ClockAction(page)
            val viewport = AxisViewport(action.points)
            frames.mount { view ->
                view.setContent {
                    Box(Modifier.fillMaxSize().clockGestures(viewport, action, rememberCoroutineScope()))
                }
                frames.advance(SETUP)
                (view.getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
                view.flingAndPress(action, viewport)
            }
            run.drain()
            assertTrue(run.inputs.isEmpty())
        }
    }

    @Test
    fun aDotAndItsStatementShareAHighlightWithoutSubmittingTheRow() {
        ClockFixture(InfoTarget(GROUP, "a")).use { run ->
            val page = checkNotNull(run.open(run.info, ClockAnswers(rows = true)))
            val action = ClockAction(page)
            val plain = TextStyle.Default
            val style = ClockStyle(plain, plain, plain, "Choose time", "min")
            frames.mount { view ->
                view.setContent { StudioTheme { clockPanel(action, style, Modifier.fillMaxSize()) } }
                frames.advance(SETUP)
                val root = view.getChildAt(ZERO) as RootForTest
                root.measureAndLayoutForTest()
                val start = SystemClock.uptimeMillis()
                view.touch(start, ZERO, MotionEvent.ACTION_DOWN, EDGE, view.height - BOTTOM)
                view.touch(start, ONE, MotionEvent.ACTION_UP, EDGE, view.height - BOTTOM)
                assertEquals(action.points.first(), action.first)
                frames.advance(SETUP)
                root.measureAndLayoutForTest()
                val nodes = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
                val selected = nodes.single { it.config.getOrNull(SemanticsProperties.Selected) == true }
                val select = checkNotNull(selected.config[SemanticsActions.OnClick].action)
                assertTrue(select())
                assertNull(action.first)
                assertTrue(select())
                assertEquals(action.points.first(), action.first)
            }
            run.drain()
            assertTrue(run.inputs.isEmpty())
        }
    }

    /** A day from the first one the finger begins anew, and only the line that counts now is marked. */
    @Test
    fun aLineADayAwayIsTheFirstOneAndIsMarkedAlone() {
        val hours = listOf("22:00", "23:00", "22:00").map { checkNotNull(StoryClock.parse(it).getOrNull()) }
        val answer = Target.Time(hours[ONE], hours[TWO])
        ClockFixture(answer, policy = ClockPolicy(hours = hours)).use { run ->
            run.uncover()
            val action = ClockAction(checkNotNull(run.open(run.file(LOG), ClockAnswers(intervals = true))))
            action.tap(action.points.first())
            action.tap(action.points.last())
            assertEquals(listOf(action.points.last(), null), listOf(action.first, action.last))
            assertTrue(run.inputs.isEmpty())
            action.tap(action.points[ONE])
            run.assertOnly(Input.Submit(ZERO, answer))
        }
    }

    private fun ComposeView.flingAndPress(
        action: ClockAction,
        viewport: AxisViewport,
    ) {
        val widthDp = width.toFloat()

        fun current() = checkNotNull(viewport.at(widthDp))
        val center = widthDp / TWO
        viewport.transform(current(), center.toDouble(), ZOOM, ZERO.toFloat())
        val initial = current()
        val start = SystemClock.uptimeMillis()
        touch(start, ZERO, MotionEvent.ACTION_DOWN, center, PAN)
        touch(start, ONE, MotionEvent.ACTION_MOVE, center - STEP, PAN)
        touch(start, TWO, MotionEvent.ACTION_MOVE, center - TWO * STEP, PAN)
        touch(start, THREE, MotionEvent.ACTION_UP, center - THREE * STEP, PAN)
        val released = current()
        assertTrue(released.firstMinute > initial.firstMinute)
        frames.advance(SETUP)
        val moving = current()
        assertTrue(moving.firstMinute > released.firstMinute)
        val point = action.points.minBy { kotlin.math.abs(moving.position(it.at.epochMinute) - center) }
        val x = moving.position(point.at.epochMinute).toFloat()
        val press = SystemClock.uptimeMillis()
        touch(press, ZERO, MotionEvent.ACTION_DOWN, x)
        frames.advance(SETUP)
        assertEquals(moving, current())
        touch(press, FOUR, MotionEvent.ACTION_UP, x)
        assertEquals(point, action.first)
    }

    private fun ComposeView.touch(
        start: Long,
        frame: Int,
        type: Int,
        x: Float,
        y: Float = BASELINE,
    ) {
        val event = MotionEvent.obtain(start, start + FRAME_MS * frame, type, x, y, ZERO)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private companion object {
        const val FRAME_MS = 16L
        const val SETUP = FRAME_MS * FOUR
        const val ZOOM = 2f
        const val STEP = 18f
        const val BASELINE = 42f
        const val PAN = 86f
        const val EDGE = 24f
        const val BOTTOM = 90f
    }
}
