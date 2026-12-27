package studio.ui.testkit.audit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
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
internal class MountedScaledLineTest {
    @Test
    fun shrinkingDoesNotTurnContactOrAFractionalGapIntoAnOverlap() = checkEdges(false, UNIT, SMALL, BACK)

    @Test
    fun enlargingStillFindsAnOverlapAtTheBottomOfTheLine() = checkEdges(false, LARGE)

    @Test
    fun croppedRightAlignedTextKeepsItsScaledLeadingEdge() = checkEdges(true, UNIT, SMALL, BACK, LARGE)

    private fun checkEdges(
        horizontal: Boolean,
        vararg scales: Float,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val activity = owner.get()
            val clip = Offset(if (horizontal) CLIP_X else ORIGIN, CLIP_Y)
            // Calibrate only the two local typographic boxes, independent of the audit's coordinate conversion.
            val (first, second) = activity.mount(clip, UNIT, START).labels()
            val line = first.localLine()
            val other = second.localLine()
            for (scale in scales) {
                val left = START.x + line.left * scale
                val bottom = START.y + line.bottom * scale
                assertTrue(left > clip.x && START.y + line.top * scale < clip.y && clip.y < bottom)
                for (gap in listOf(-STEP, ORIGIN, STEP)) {
                    val probe = other.probeAt(horizontal, left, bottom, gap)
                    val view = activity.mount(clip, scale, probe)
                    view.checkPair(gap < ORIGIN, clip, scale, probe)
                }
            }
        }
    }

    private fun Rect.probeAt(
        horizontal: Boolean,
        leading: Float,
        lowerEdge: Float,
        gap: Float,
    ): Offset =
        if (horizontal) {
            Offset(leading - right - gap, START.y)
        } else {
            Offset(START.x, lowerEdge - top + gap)
        }

    private fun ComponentActivity.mount(
        clip: Offset,
        scale: Float,
        probe: Offset,
    ): ComposeView {
        val view = ComposeView(this)
        setContentView(view)
        view.setContent {
            Box(Modifier.fillMaxSize()) {
                val panel = Modifier.size(LABEL_WIDTH.dp, LABEL_HEIGHT.dp)
                Box(Modifier.layer(clip).size(HOST_WIDTH.dp, HOST_HEIGHT.dp).clipToBounds()) {
                    val align = if (clip.x > ORIGIN) TextAlign.Right else TextAlign.Left
                    BasicText("Edge", panel.layer(START - clip, scale), style = TextStyle(textAlign = align))
                }
                BasicText("Tip", panel.layer(probe))
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        view.measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
        )
        view.layout(ZERO, ZERO, WIDTH, HEIGHT)
        return view
    }

    private fun Modifier.layer(
        at: Offset,
        factor: Float = UNIT,
    ) = graphicsLayer {
        transformOrigin = TransformOrigin(ORIGIN, ORIGIN)
        scaleX = factor
        scaleY = factor
        translationX = at.x
        translationY = at.y
    }

    private fun ComposeView.labels(): List<SemanticsNode> {
        val owner = getChildAt(ZERO) as RootForTest
        owner.measureAndLayoutForTest()
        val nodes = owner.semanticsOwner.getAllSemanticsNodes(false)
        return nodes.filter { SemanticsActions.GetTextLayoutResult in it.config }.also { assertEquals(PAIR, it.size) }
    }

    private fun SemanticsNode.localLine(): Rect {
        val results = mutableListOf<TextLayoutResult>()
        assertTrue(checkNotNull(config[SemanticsActions.GetTextLayoutResult].action)(results))
        return with(results.single()) {
            assertEquals(SINGLE, lineCount)
            assertTrue(getLineBottom(ZERO) < LABEL_HEIGHT)
            assertTrue(getLineLeft(ZERO) == ORIGIN || multiParagraph.width == size.width.toFloat())
            Rect(getLineLeft(ZERO), getLineTop(ZERO), getLineRight(ZERO), getLineBottom(ZERO))
        }
    }

    private fun ComposeView.checkPair(
        overlap: Boolean,
        clip: Offset,
        scale: Float,
        probe: Offset,
    ) {
        val (first, second) = labels()
        assertTrue(first.boundsInRoot.overlaps(second.boundsInRoot))
        assertEquals(maxOf(clip.x, START.x), first.boundsInRoot.left, EPSILON)
        assertEquals(clip.y, first.boundsInRoot.top, EPSILON)
        assertEquals(START.y + LABEL_HEIGHT * scale, first.boundsInRoot.bottom, EPSILON)
        assertEquals(probe.x, second.boundsInRoot.left, EPSILON)
        assertEquals(probe.y, second.boundsInRoot.top, EPSILON)
        val reports = mutableListOf<String>()
        val audit = JourneyAudit(setOf(STAGE), resources.configuration.fontScale)
        audit.reportOverlap = { reports.add(it) }
        audit.observe(STAGE, this, dark = true)
        assertEquals(overlap, reports.isNotEmpty(), "scale=$scale clip=$clip probe=$probe")
        if (!overlap) return audit.verify(emptyMap())
        val pair = "text${second.id},text${first.id}"
        assertTrue("overlap=$pair root=0 observation=1" in reports.single())
        val fields = reports.single().substringAfter("second.line.dp=").substringBefore(' ')
        val (x, y, width, height) = fields.split(',').map { it.toFloat() }
        val line = first.localLine()
        assertEquals(START.x + scale * line.left, x, EPSILON)
        assertEquals(clip.y, y, EPSILON)
        assertEquals(START.x + scale * line.right, x + width, EPSILON)
        assertEquals(START.y + scale * line.bottom, y + height, EPSILON)
        val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
        val issue = checkNotNull(failure.message).lines().single()
        assertTrue("text${second.id} overlaps text${first.id} " in issue)
    }

    private companion object {
        const val STAGE = "ScaledCanary"
        const val WIDTH = 412
        const val HEIGHT = 915
        const val HOST_WIDTH = 320
        const val HOST_HEIGHT = 96
        const val LABEL_WIDTH = 192
        const val LABEL_HEIGHT = 48
        const val ZERO = 0
        const val SINGLE = 1
        const val PAIR = 2
        const val UNIT = 1f
        const val SMALL = 0.875f
        const val BACK = 0.92f
        const val LARGE = 1.25f
        const val ORIGIN = 0f
        const val STEP = 0.25f
        const val EPSILON = 0.001f
        const val CLIP_X = 80.5f
        const val CLIP_Y = 28.75f
        const val START_X = 37.25f
        const val START_Y = 24.25f
        val START = Offset(START_X, START_Y)
    }
}
