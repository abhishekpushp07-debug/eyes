package studio.ui.testkit.audit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class MountedLineBoundaryTest {
    @Test
    fun contactWithTheRootEdgeLeavesOnlyTheTruncation() = checkBoundary(ZERO)

    @Test
    fun oneVisiblePixelKeepsTheOverlapAndTheTruncation() = checkBoundary(ONE)

    private fun checkBoundary(pixels: Int) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val top = HEIGHT - pixels
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                Box(Modifier.fillMaxSize()) {
                    val panel = Modifier.size(PANEL.dp, ROW.dp)
                    BasicText("W".repeat(PANEL), panel, overflow = TextOverflow.Ellipsis, maxLines = ONE)
                    // The parent has no clip. Both labels keep their full layout past the physical root.
                    repeat(PAIR) { BasicText("Pair", Modifier.offset(y = top.dp).then(panel)) }
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            view.layout(ZERO, ZERO, WIDTH, HEIGHT)
            val root = view.getChildAt(ZERO) as RootForTest
            root.measureAndLayoutForTest()
            val nodes = root.semanticsOwner.getAllSemanticsNodes(false)
            val labels = nodes.filter { SemanticsActions.GetTextLayoutResult in it.config }
            assertEquals(ONE + PAIR, labels.size)
            assertTrue(labels.first().layout().isLineEllipsized(ZERO))
            val bounds = root.semanticsOwner.rootSemanticsNode.boundsInRoot
            assertEquals(HEIGHT.toFloat(), bounds.bottom)
            val lines = labels.drop(ONE).map { it.expectedLine(top, bounds, pixels) }
            assertEquals(lines.first(), lines.last())
            view.checkAudit(lines.first(), pixels)
        }
    }

    private fun SemanticsNode.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        assertTrue(checkNotNull(config[SemanticsActions.GetTextLayoutResult].action)(results))
        return results.single()
    }

    private fun SemanticsNode.expectedLine(
        top: Int,
        root: Rect,
        pixels: Int,
    ): Rect {
        assertTrue(layoutInfo.isPlaced)
        assertEquals(Rect(ORIGIN, top.toFloat(), PANEL.toFloat(), (top + ROW).toFloat()), boundsInRoot)
        val text = layout()
        assertEquals(ONE, text.lineCount)
        assertEquals(ORIGIN, text.getLineTop(ZERO))
        assertEquals(ORIGIN, text.getLineLeft(ZERO))
        assertTrue(text.getLineBottom(ZERO) > ONE && text.getLineRight(ZERO) > ORIGIN)
        val line = Rect(ORIGIN, top.toFloat(), text.getLineRight(ZERO), top + text.getLineBottom(ZERO))
        return line.intersect(root).also { assertEquals(pixels.toFloat(), it.height) }
    }

    private fun ComposeView.checkAudit(
        line: Rect,
        pixels: Int,
    ) {
        val reports = mutableListOf<String>()
        val audit = JourneyAudit(setOf(STAGE), resources.configuration.fontScale)
        audit.reportOverlap = { reports.add(it) }
        audit.observe(STAGE, this, dark = true)
        val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
        val issues = checkNotNull(failure.message).lines()
        assertEquals(ONE + pixels, issues.size)
        assertTrue("ellipsis" in issues.single { " clipped " in it })
        assertEquals(pixels, reports.size)
        if (pixels == ZERO) return
        assertTrue(issues.any { " overlaps " in it })
        val fields = "${line.left},${line.top},${line.width},${line.height}"
        assertTrue("first.line.dp=$fields " in reports.single())
        assertTrue("second.line.dp=$fields" in reports.single())
    }

    private companion object {
        const val ZERO = 0
        const val ORIGIN = 0f
        const val ONE = 1
        const val PAIR = 2
        const val WIDTH = 412
        const val HEIGHT = 915
        const val PANEL = 128
        const val ROW = 48
        const val STAGE = "LineBoundary"
    }
}
