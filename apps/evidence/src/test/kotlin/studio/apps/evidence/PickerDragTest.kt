package studio.apps.evidence

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.picker.PickerLayer
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PickerDragTest {
    private var displayed by mutableStateOf(pickerFixture())
    private var open by mutableStateOf(true)
    private var closed = NONE

    private fun mounted(
        reduceMotion: Boolean = false,
        check: (ComposeView) -> Unit,
    ) {
        withShell({
            StudioTheme(reduceMotion = reduceMotion) {
                PickerLayer(displayed, open, { closed++ }) {}
            }
        }) { view ->
            view.settleShell(SETTLED)
            check(view)
        }
    }

    @Test
    fun slowHandleDragReturnsBelowFortyPercentAndClosesAboveIt() =
        mounted { view ->
            val start = view.panel().top
            view.dragHandle(SHORT)
            assertEquals(NONE, closed)
            assertEquals(start, view.panel().top)
            view.dragHandle(LONG)
            assertEquals(ONCE, closed)
        }

    @Test
    fun aDragCannotCloseAReplacementInventory() =
        mounted { view ->
            val start = view.panel().top
            view.dragHandle(LONG) { displayed = pickerFixture() }
            assertEquals(NONE, closed)
            assertEquals(start, view.panel().top)
            view.dragHandle(LONG)
            assertEquals(ONCE, closed)
        }

    @Test
    fun aDragCannotCloseAnotherOpeningOfTheSameInventory() =
        mounted(reduceMotion = true) { view ->
            val start = view.panel().top
            view.dragHandle(LONG) {
                open = false
                view.settleShell()
                open = true
            }
            assertEquals(NONE, closed)
            assertEquals(start, view.panel().top)
            view.dragHandle(LONG)
            assertEquals(ONCE, closed)
        }

    @Test
    fun scrollingThePickerBodyDoesNotDragTheSheet() =
        mounted { view ->
            view.resizeShell(NARROW, SMALL)
            val sheet = view.panel()
            val scroll = view.shellNodes().first { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }
            val range = scroll.config[SemanticsProperties.VerticalScrollAxisRange]
            assertTrue(range.maxValue() > NONE)
            val before = range.value()
            view.drag(sheet.top + CONTENT_Y, -SCROLL_DISTANCE) {}
            assertTrue(range.value() > before)
            assertEquals(sheet, view.panel())
            assertEquals(NONE, closed)
        }

    private fun ComposeView.panel() = shellNodes().single { it.config.contains(SemanticsActions.Dismiss) }.boundsInRoot

    private fun ComposeView.dragHandle(
        fraction: Float,
        interrupt: () -> Unit = {},
    ) {
        val title = shellNodes().single { it.config.getOrNull(SemanticsProperties.Focused) == true }
        val start = panel()
        drag(title.boundsInRoot.top - TITLE_TO_HANDLE, start.height * fraction) {
            assertTrue(panel().top > start.top)
            interrupt()
        }
    }

    private fun ComposeView.drag(
        y: Float,
        distance: Float,
        interrupt: () -> Unit,
    ) {
        val start = SystemClock.uptimeMillis()
        for (step in NONE..RELEASE) {
            if (step > NONE) settleShell(SLOW)
            val action =
                when (step) {
                    NONE -> MotionEvent.ACTION_DOWN
                    RELEASE -> MotionEvent.ACTION_UP
                    else -> MotionEvent.ACTION_MOVE
                }
            val point = y + distance * minOf(step, MOVES) / MOVES
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, width / CENTER, point, NONE)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
            if (step == INTERRUPT) interrupt()
        }
        settleShell(SETTLED)
    }

    private companion object {
        const val NONE = 0
        const val ONCE = 1
        const val SHORT = 0.25f
        const val LONG = 0.60f
        const val CENTER = 2f
        const val MOVES = 9
        const val RELEASE = MOVES + 1
        const val INTERRUPT = 7
        const val SLOW = 4
        const val SETTLED = 36
        const val NARROW = 360
        const val SMALL = 450
        const val CONTENT_Y = 165f
        const val SCROLL_DISTANCE = 96f
        const val TITLE_TO_HANDLE = 14f
    }
}
