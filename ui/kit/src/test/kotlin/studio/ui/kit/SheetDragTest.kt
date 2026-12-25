package studio.ui.kit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.OverlayHost
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class SheetDragTest {
    private val frames = ViewFrames()
    private var closed = ZERO
    private val page = mutableStateOf("Share")

    @Test
    fun narrowContentKeepsTheHandleCenteredAndTheWholeHeaderDraggable() =
        sheet { view ->
            val panel = view.panel()
            val y = panel.top + HANDLE
            val image = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            val center = panel.center.x.toInt()
            val ground = image.getPixel(center, y.toInt() + CLEAR)
            assertNotEquals(ground, image.getPixel(center, y.toInt()))
            assertEquals(ground, image.getPixel(center - CLEAR, y.toInt()))
            assertEquals(ground, image.getPixel(center + CLEAR, y.toInt()))
            view.drag(y, panel.height * SHORT)
            assertEquals(ZERO, closed)
            assertEquals(panel, view.panel())
            view.drag(y, panel.height * LONG)
            assertEquals(ONCE, closed)
        }

    @Test
    fun aDragCannotDismissTheNextSheet() =
        sheet { view ->
            val panel = view.panel()
            view.drag(panel.top + HANDLE, panel.height * LONG) { page.value = "Details" }
            assertEquals(ZERO, closed)
            assertEquals(panel, view.panel())
            view.drag(panel.top + HANDLE, panel.height * LONG)
            assertEquals(ONCE, closed)
        }

    @Test
    fun aFastShortFlingOnTheTitleCloses() =
        sheet { view ->
            view.drag(view.heading().center.y, view.panel().height * FLICK, FAST)
            assertEquals(ONCE, closed)
        }

    @Test
    fun bodyHandsDownwardPullsAtTheTopToTheSheet() =
        sheet { view ->
            val panel = view.panel()
            val body = view.heading().bottom + BODY_INSET
            view.drag(body, panel.height * SHORT)
            assertEquals(ZERO, closed)
            assertEquals(panel, view.panel())
            view.drag(body, panel.height * LONG)
            assertEquals(ONCE, closed)
        }

    @Test
    fun scrollingKeepsTheHeadingFixedAndUsesTheBodyOffsetBeforePulling() =
        sheet(height = TALL) { view ->
            val panel = view.panel()
            val heading = view.heading()
            val axis = SemanticsProperties.VerticalScrollAxisRange
            val range = view.nodes().single { axis in it.config }.config[axis]
            view.drag(panel.center.y, -SCROLL)
            assertTrue(range.value() > BACK)
            assertEquals(heading, view.heading())
            view.drag(panel.center.y, BACK)
            assertTrue(range.value() > ZERO)
            assertEquals(heading, view.heading())
            assertEquals(panel, view.panel())
            assertEquals(ZERO, closed)
        }

    @Test
    fun requiredSheetsDoNotFollowOrDismiss() =
        sheet(required = true) { view ->
            val panel = view.panel()
            view.drag(view.heading().center.y, panel.height * LONG)
            view.drag(panel.center.y, panel.height * LONG)
            assertEquals(panel, view.panel())
            assertEquals(ZERO, closed)
        }

    private fun sheet(
        height: Int = COMPACT,
        required: Boolean = false,
        check: (ComposeView) -> Unit,
    ) {
        frames.mount { view ->
            view.setContent {
                val sheet = BottomSheet(page.value, required) { Box(Modifier.height(height.dp)) }
                StudioTheme { OverlayHost(sheet, { closed++ }) {} }
            }
            view.layoutParams =
                view.layoutParams.apply {
                    width = WIDTH
                    this.height = HEIGHT
                }
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, WIDTH, HEIGHT)
            frames.advance(SETTLED)
            check(view)
        }
    }

    private fun ComposeView.nodes() = (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(false)

    private fun ComposeView.panel() = nodes().single { SemanticsProperties.PaneTitle in it.config }.boundsInRoot

    private fun ComposeView.heading() = nodes().single { SemanticsProperties.Focused in it.config }.boundsInRoot

    private fun ComposeView.drag(
        y: Float,
        distance: Float,
        stepMs: Long = SLOW,
        beforeUp: () -> Unit = {},
    ) {
        val start = SystemClock.uptimeMillis()
        for (step in ZERO..UP) {
            if (step == UP) beforeUp()
            if (step > ZERO) frames.advance(stepMs)
            val action =
                when (step) {
                    ZERO -> MotionEvent.ACTION_DOWN
                    UP -> MotionEvent.ACTION_UP
                    else -> MotionEvent.ACTION_MOVE
                }
            val position = y + distance * minOf(step, MOVES) / MOVES
            val event = MotionEvent.obtain(start, start + step * stepMs, action, X, position, ZERO)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            try {
                val handled = dispatchTouchEvent(event)
                // A replacement sheet has retired the pointer target before the old gesture releases.
                if (step != UP) assertTrue(handled)
            } finally {
                event.recycle()
            }
        }
        frames.advance(SETTLED)
    }

    private companion object {
        const val ZERO = 0
        const val ONCE = 1
        const val WIDTH = 360
        const val HEIGHT = 640
        const val X = 180f
        const val HANDLE = 26f
        const val CLEAR = 20
        const val BODY_INSET = 48f
        const val SHORT = 0.15f
        const val FLICK = 0.25f
        const val LONG = 0.45f
        const val SCROLL = 180f
        const val BACK = 80f
        const val MOVES = 8
        const val UP = MOVES + 1
        const val SLOW = 64L
        const val FAST = 4L
        const val SETTLED = 640L
        const val COMPACT = 260
        const val TALL = 960
    }
}
