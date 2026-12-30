package studio.ui.testkit.audit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class MountedJourneyAuditTest {
    @Test
    fun measuredFailuresIdentifyBoundsAndEllipsisWithoutExposingContent() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            var ellipsized = false
            view.setContent {
                Column {
                    Row {
                        val button = Modifier.size(TARGET.dp)
                        Box(button.clickable(onClickLabel = GOOD) {})
                        Box(button.scale(HALF, FULL).clickable(onClickLabel = SMALL) {})
                    }
                    Box {
                        BasicText(
                            SENTINEL.repeat(REPEATS),
                            Modifier.width(TARGET.dp),
                            maxLines = SINGLE,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { ellipsized = it.isLineEllipsized(FIRST) },
                        )
                        BasicText(OVERLAY)
                    }
                }
            }
            measure(view)
            assertTrue(ellipsized)
            verifyDiagnostics(view)
        }
    }

    @Test
    fun aScrollSliceRetainsItsFullLayoutAndVisibleTargetFailure() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                Box {
                    val area = Modifier.size(TARGET.dp, VIEWPORT.dp)
                    Column(area.verticalScroll(rememberScrollState(initial = SHIFT))) {
                        val button = Modifier.size(TARGET.dp)
                        Box(button.scale(HALF, FULL).clickable(onClickLabel = SMALL) {})
                        Box(button.clickable(onClickLabel = GOOD) {})
                    }
                }
            }
            measure(view)
            verifyScrollSlice(view)
        }
    }

    @Test
    fun aNestedComposeControlIsAuditedOnceInItsOwnRoot() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            for (scale in listOf(HALF, FULL)) {
                val (view, nested) = mountedPair(owner.get(), scale)
                val root = nested.getChildAt(FIRST) as RootForTest
                val nodes = root.semanticsOwner.getAllSemanticsNodes(true)
                val control = nodes.single { it.config.getOrNull(SemanticsActions.OnClick)?.label == SMALL }
                assertTrue(control.boundsInWindow.top > control.boundsInRoot.top)
                assertEquals(TARGET, control.touchBoundsInRoot.width)
                assertEquals(TARGET * scale, control.touchBoundsInRoot.height)
                val reports = mutableListOf<String>()
                val audit = JourneyAudit(emptySet(), view.resources.configuration.fontScale)
                audit.reportTarget = { reports.add(it) }
                audit.observe(STAGE, view, dark = true)
                if (scale == FULL) {
                    audit.verify(emptyMap())
                    assertTrue(reports.isEmpty())
                } else {
                    val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
                    val id = "control${control.id}"
                    assertTrue("$id target " in checkNotNull(failure.message).lines().single())
                    val layout = Rect(control.positionInRoot, control.size.toSize())
                    assertEquals(
                        "target=$id root=1 observation=1 scale=1.0 layout${layout.diagnostic()} " +
                            "visible${control.boundsInRoot.diagnostic()} " +
                            "touch${control.touchBoundsInRoot.diagnostic()} " +
                            "viewport.dp=none focused=false placed=true",
                        reports.single(),
                    )
                }
            }
        }
    }

    @Test
    fun decorationIsNotAnEmptySecondWindow() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val (view, _) = mountedPair(owner.get(), null)
            val audit = JourneyAudit(emptySet(), view.resources.configuration.fontScale)
            audit.observe(STAGE, view, dark = true)
            audit.verify(emptyMap())
        }
    }

    @Test
    fun childTextCannotCertifyAnUnmeasuredCriticalScreen() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val (view, nested) = mountedPair(owner.get(), null)
            nested.setContent { BasicText("A") }
            measure(view)
            val audit = JourneyAudit(setOf(STAGE), view.resources.configuration.fontScale)
            audit.observe(STAGE, view, dark = true)
            val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
            assertEquals("missing measured text at $STAGE", failure.message)
        }
    }

    private fun mountedPair(
        activity: ComponentActivity,
        scale: Float?,
    ): Pair<ComposeView, ComposeView> {
        val view = ComposeView(activity)
        activity.setContentView(view)
        val nested = ComposeView(activity)
        val button = Modifier.size(TARGET.dp)
        nested.setContent {
            if (scale == null) Box(button) else Box(button.scale(FULL, scale).clickable(onClickLabel = SMALL) {})
        }
        view.setContent {
            Column {
                Box(button.clickable(onClickLabel = GOOD) {})
                AndroidView(factory = { nested }, modifier = button)
            }
        }
        measure(view)
        return view to nested
    }

    private fun measure(view: ComposeView) {
        shadowOf(Looper.getMainLooper()).idle()
        val spec = MeasureSpec.makeMeasureSpec(WINDOW, MeasureSpec.EXACTLY)
        view.measure(spec, spec)
        view.layout(FIRST, FIRST, WINDOW, WINDOW)
    }

    private fun verifyScrollSlice(view: ComposeView) {
        val root = view.getChildAt(FIRST) as RootForTest
        val nodes = root.semanticsOwner.getAllSemanticsNodes(true)
        val viewport = nodes.single { SemanticsProperties.VerticalScrollAxisRange in it.config }
        val partial = nodes.single { it.config.getOrNull(SemanticsActions.OnClick)?.label == SMALL }
        val full = nodes.single { it.config.getOrNull(SemanticsActions.OnClick)?.label == GOOD }
        assertEquals(VIEWPORT, viewport.boundsInRoot.height)
        assertEquals(TARGET, full.touchBoundsInRoot.height)
        assertEquals(TARGET, partial.size.height.toFloat())
        assertEquals(-SHIFT.toFloat(), partial.positionInRoot.y)
        assertEquals(TARGET - SHIFT, partial.boundsInRoot.height)
        // The clickable retains its touch height past this viewport. Only its transformed width fails.
        assertEquals(TARGET, partial.touchBoundsInRoot.height)
        assertEquals(TARGET * HALF, partial.touchBoundsInRoot.width)

        val audit = JourneyAudit(emptySet(), view.resources.configuration.fontScale)
        val reports = mutableListOf<String>()
        audit.reportTarget = { reports.add(it) }
        audit.observe(STAGE, view, dark = true)
        val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
        val message = checkNotNull(failure.message)
        val id = "control${partial.id}"
        val layout = Rect(partial.positionInRoot, partial.size.toSize())
        assertEquals(
            "target=$id root=0 observation=1 scale=1.0 layout${layout.diagnostic()} " +
                "visible${partial.boundsInRoot.diagnostic()} touch${partial.touchBoundsInRoot.diagnostic()} " +
                "viewport${viewport.boundsInRoot.diagnostic()} focused=false placed=true",
            reports.single(),
        )
        assertTrue("$id target " in message.lines().single())
        assertFalse(SMALL in message || GOOD in message)
    }

    private fun verifyDiagnostics(view: ComposeView) {
        val root = view.getChildAt(FIRST) as RootForTest
        val nodes = root.semanticsOwner.getAllSemanticsNodes(true)

        fun button(label: String): Rect =
            nodes.single { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }.touchBoundsInRoot

        val small = button(SMALL)
        assertEquals(TARGET, button(GOOD).width)
        assertEquals(TARGET, button(GOOD).height)
        assertEquals(TARGET * HALF, small.width)
        assertEquals(TARGET, small.height)

        val audit = JourneyAudit(setOf(STAGE), view.resources.configuration.fontScale)
        audit.observe(STAGE, view, dark = true)
        val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
        val message = checkNotNull(failure.message)
        assertEquals(ISSUES, message.lines().size)
        assertFalse(listOf(SENTINEL, OVERLAY, SMALL, GOOD).any { it in message })
        val target = message.lines().single { " target " in it }
        assertTrue(small.diagnostic() in target)
        assertFalse(".placed=" in target)
        verifyOverlap(message, root.semanticsOwner.getAllSemanticsNodes(false))
    }

    private fun verifyOverlap(
        message: String,
        nodes: List<SemanticsNode>,
    ) {
        fun label(value: String) =
            nodes.single {
                it.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.singleOrNull()
                    ?.text == value
            }

        val under = label(SENTINEL.repeat(REPEATS))
        val over = label(OVERLAY)
        assertTrue(under.layoutInfo.isPlaced && over.layoutInfo.isPlaced)
        assertTrue(under.boundsInRoot.overlaps(over.boundsInRoot))
        val clipped = message.lines().single { " clipped " in it }
        val tag = clipped.substringBefore(" clipped ").substringAfterLast(' ')
        assertTrue(tag.startsWith("text${under.id}[ellipsis") && tag.endsWith("]"))
        val geometry = "$tag${under.boundsInRoot.diagnostic()} $tag.placed=true"
        assertTrue(geometry in clipped)
        val overlap = message.lines().single { " overlaps " in it }
        assertTrue(geometry in overlap)
        val other = "text${over.id}"
        assertTrue("$other${over.boundsInRoot.diagnostic()} $other.placed=true" in overlap)
    }

    private fun Rect.diagnostic(): String = ".dp=$left,$top,$width,$height"

    private companion object {
        const val FIRST = 0
        const val SINGLE = 1
        const val WINDOW = 256
        const val TARGET = 48f
        const val SHIFT = 24
        const val VIEWPORT = 72f
        const val HALF = 0.5f
        const val FULL = 1f
        const val REPEATS = 8
        const val ISSUES = 3
        const val OVERLAY = "OverlayCanary"
        const val STAGE = "synthetic"
        const val GOOD = "CanaryGoodLabel"
        const val SMALL = "CanaryShortLabel"
        const val SENTINEL = "CanaryEllipsizedText"
    }
}
