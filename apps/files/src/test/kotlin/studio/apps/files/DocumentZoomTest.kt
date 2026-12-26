package studio.apps.files

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentActions
import studio.apps.files.doc.DocumentLineText
import studio.apps.files.doc.DocumentLocation
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.documentScreen
import studio.kernel.AssetId
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class DocumentZoomTest {
    private val frames = ViewFrames()

    @Test
    fun doubleTappingTheLastSearchHitKeepsItsCentreVisibleThroughResize() {
        val rows = List(LINES) { if (it == LINES.dec()) HIT else "Entry $it" }
        val page = TypedPage(DocTemplates.resolve("typewriter"), listOf(rows.joinToString("\n")))
        val location = DocumentLocation(LINES, "Last")
        val window = IntSize(WIDTH, HEIGHT)
        val resized = IntSize(WIDTH, HEIGHT - SHRINK)
        frames.mount { view ->
            view.setContent {
                StudioTheme {
                    documentScreen(AssetId("notes"), persistentListOf(page), DocumentActions(null), location)
                }
            }
            val at = view.visibleHit(window, FIT)
            view.tap(at)
            frames.advance(TAP_GAP_MS)
            view.tap(at)
            val zoomed = view.visibleHit(window, DOUBLE)
            assertEquals(at.x, zoomed.x, TOLERANCE)
            assertEquals(at.y, zoomed.y, TOLERANCE)
            view.visibleHit(resized, DOUBLE)
        }
    }

    private fun ComposeView.visibleHit(
        window: IntSize,
        expectedScale: Float,
    ): Offset {
        layoutParams =
            layoutParams.apply {
                width = window.width
                height = window.height
            }
        repeat(SETTLE_FRAMES) {
            frames.advance(FRAME_MS)
            measure(
                MeasureSpec.makeMeasureSpec(window.width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(window.height, MeasureSpec.EXACTLY),
            )
            layout(ZERO, ZERO, window.width, window.height)
            (getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
        }
        assertEquals(window, IntSize(width, height))
        val root = getChildAt(ZERO) as RootForTest
        val nodes = root.semanticsOwner.getAllSemanticsNodes(true)
        val viewport = nodes.single { SemanticsActions.ScrollToIndex in it.config }.boundsInRoot
        val line = nodes.single { it.config.getOrNull(DocumentLineText) == HIT }
        val coordinates = line.layoutInfo.coordinates
        val origin = coordinates.localToRoot(Offset.Zero)
        val pixel = coordinates.localToRoot(Offset(FIT, ZERO.toFloat()))
        assertEquals(expectedScale, (pixel - origin).getDistance(), TOLERANCE)
        // The clipped bounds can retain a sliver even when the original centre is gone.
        val centre = coordinates.localToRoot(Offset(line.size.width / DOUBLE, line.size.height / DOUBLE))
        assertTrue(centre in viewport && centre in line.boundsInRoot)
        assertEquals(line.size.height * expectedScale, line.boundsInRoot.height, TOLERANCE)
        assertFalse(line.config[SemanticsProperties.Selected])
        return centre
    }

    private fun ComposeView.tap(at: Offset) {
        val down = SystemClock.uptimeMillis()
        val finger =
            MotionEvent.PointerProperties().apply {
                id = ZERO
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        val point =
            MotionEvent.PointerCoords().apply {
                x = at.x
                y = at.y
                pressure = FULL
                size = FULL
            }
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event =
                MotionEvent.obtain(
                    down,
                    SystemClock.uptimeMillis(),
                    action,
                    ONE,
                    arrayOf(finger),
                    arrayOf(point),
                    ZERO,
                    ZERO,
                    FULL,
                    FULL,
                    ZERO,
                    ZERO,
                    InputDevice.SOURCE_TOUCHSCREEN,
                    ZERO,
                )
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
            frames.advance(FRAME_MS)
        }
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val FULL = 1f
        const val FIT = 1f
        const val DOUBLE = 2f
        const val TOLERANCE = 0.01f
        const val LINES = 40
        const val HIT = "Last entry"
        const val FRAME_MS = 16L
        const val TAP_GAP_MS = 64L
        const val SETTLE_FRAMES = 24
        const val WIDTH = 360
        const val HEIGHT = 640
        const val SHRINK = 120
    }
}
