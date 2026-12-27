package studio.ui.testkit.audit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.kit.layout.PhoneFrame
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

// At mdpi the expected rectangles below are both the pixels placed and the dp reported.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class MountedRootTargetTest {
    @Test
    fun aCornerOutsideTheWindowFails() = translated(CORNER, ZERO, CORNER_SLICE, framed = false)

    @Test
    fun aCornerClippedByTheFrameFails() = translated(CORNER, ZERO, CORNER_SLICE, framed = true)

    @Test
    fun oneMissingPixelFails() = translated(OVER, RISE, ONE_SHORT, framed = false)

    @Test
    fun oneMissingPixelInTheFrameFails() = translated(OVER, RISE, ONE_SHORT, framed = true)

    @Test
    fun anExactFitAtTheEdgePasses() = translated(FIT, RISE, FULL, framed = false)

    @Test
    fun anExactFitInTheFramePasses() = translated(FIT, RISE, FULL, framed = true)

    @Test
    fun aBareTargetPastTheRightEdgeDoesNotDisappear() = translated(WIDTH - SHIFT, RISE, EMPTY, framed = false)

    @Test
    fun aSmallIconWithAFullTouchRegionPasses() {
        mounted { view ->
            view.setContent { Box(Modifier.fillMaxSize()) { target(INSET, INSET, side = ICON) } }
            view.measureWindow(WIDTH, HEIGHT)
            val node = view.targetNode()
            assertEquals(square(INSET, INSET, ICON), node.boundsInRoot)
            assertEquals(square(HIT, HIT, SIDE), node.touchBoundsInRoot)
            view.assertAudit(view, ZERO, node.touchBoundsInRoot)
        }
    }

    @Test
    fun aNestedTargetUsesItsOwnNarrowerWindowEvenFromTheOuterHost() {
        for (x in listOf(SIDE.inc(), SIDE)) {
            mounted { outer ->
                val inner = ComposeView(outer.context)
                inner.setContent { Box(Modifier.fillMaxSize()) { target(x, ZERO) } }
                outer.setContent {
                    Column {
                        Box(Modifier.size(SIDE.dp).clickable(onClickLabel = OTHER) {})
                        AndroidView(factory = { inner }, modifier = Modifier.size(PANEL.dp))
                    }
                }
                outer.measureWindow(OUTER, OUTER)
                val node = inner.targetNode()
                assertEquals(PANEL, inner.width)
                assertTrue(node.boundsInWindow.top > node.boundsInRoot.top)
                assertEquals(square(x, ZERO, SIDE), node.touchBoundsInRoot)
                val inside = Rect(x.toFloat(), ORIGIN, PANEL.toFloat(), SIDE.toFloat())
                outer.assertAudit(inner, NESTED, inside, host = true)
                inner.assertAudit(inner, ZERO, inside, host = true)
            }
        }
    }

    private fun translated(
        x: Int,
        y: Int,
        expected: String,
        framed: Boolean,
    ) {
        mounted { view ->
            view.setContent {
                val page: @Composable () -> Unit = {
                    Box(Modifier.fillMaxSize().offset(SHIFT.dp, (-RISE).dp)) { target(x, y) }
                }
                if (framed) StudioTheme { PhoneFrame(content = page) } else page()
            }
            view.measureWindow(WIDTH, HEIGHT)
            val node = view.targetNode()
            val raw = square(x + SHIFT, y - RISE, SIDE)
            val clipped = raw.intersect(Rect(ORIGIN, ORIGIN, WIDTH.toFloat(), HEIGHT.toFloat()))
            val inside = if (clipped.isEmpty) Rect.Zero else clipped
            assertEquals(expected, inside.fields())
            assertEquals(raw, node.touchBoundsInRoot)
            assertEquals(if (framed) inside else raw, node.boundsInRoot)
            view.assertAudit(view, ZERO, inside)
        }
    }

    private fun square(
        left: Int,
        top: Int,
        size: Int,
    ) = Rect(left.toFloat(), top.toFloat(), (left + size).toFloat(), (top + size).toFloat())

    @Composable
    private fun target(
        x: Int,
        y: Int,
        side: Int = SIDE,
    ) {
        Box(Modifier.offset(x.dp, y.dp).size(side.dp).clickable(onClickLabel = LABEL) {})
    }

    private fun ComposeView.targetNode() =
        (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(true).single {
            it.config.getOrNull(SemanticsActions.OnClick)?.label == LABEL
        }

    private fun ComposeView.assertAudit(
        owner: ComposeView,
        index: Int,
        inside: Rect,
        host: Boolean = false,
    ) {
        val audit = JourneyAudit(emptySet(), resources.configuration.fontScale)
        val targets = mutableListOf<String>()
        val contexts = mutableListOf<String>()
        audit.reportTarget = { targets.add(it) }
        audit.reportTargetContext = { contexts.add(it) }
        audit.observe("synthetic", this, dark = true)
        if (inside.width == SIDE.toFloat() && inside.height == SIDE.toFloat()) {
            audit.verify(emptyMap())
            assertTrue(targets.isEmpty() && contexts.isEmpty())
            return
        }
        val node = owner.targetNode()
        val tag = "control${node.id}"
        val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
        assertTrue("$tag target $tag.dp=${inside.fields()}" in checkNotNull(failure.message).lines().single())
        val raw = targets.single()
        assertTrue("target=$tag " in raw && "touch.dp=${node.touchBoundsInRoot.fields()} " in raw)
        val context = contexts.single()
        val identity = "$tag root=$index observation=1 scale=${resources.configuration.fontScale}"
        assertTrue(raw.startsWith("target=$identity "))
        assertTrue(context.startsWith("targetContext=$identity placed=true host=$host "))
        val root = Rect(ORIGIN, ORIGIN, owner.width.toFloat(), owner.height.toFloat())
        assertTrue("root.dp=${root.fields()} clip.dp=${inside.fields()} " in context)
    }

    private fun Rect.fields() = "$left,$top,$width,$height"

    private fun mounted(block: (ComposeView) -> Unit) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            block(view)
        }
    }

    private fun ComposeView.measureWindow(
        width: Int,
        height: Int,
    ) {
        shadowOf(Looper.getMainLooper()).idle()
        measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        layout(ZERO, ZERO, width, height)
    }

    private companion object {
        const val ZERO = 0
        const val ORIGIN = 0f
        const val SHIFT = 41
        const val RISE = 19
        const val CORNER = 352
        const val OVER = 324
        const val FIT = 323
        const val CORNER_SLICE = "393.0,0.0,19.0,29.0"
        const val ONE_SHORT = "365.0,0.0,47.0,48.0"
        const val FULL = "364.0,0.0,48.0,48.0"
        const val EMPTY = "0.0,0.0,0.0,0.0"
        const val INSET = 32
        const val ICON = 24
        const val HIT = 20
        const val PANEL = 96
        const val OUTER = 256
        const val NESTED = 1
        const val WIDTH = 412
        const val HEIGHT = 915
        const val SIDE = 48
        const val LABEL = "CornerCanary"
        const val OTHER = "OuterCanary"
    }
}
