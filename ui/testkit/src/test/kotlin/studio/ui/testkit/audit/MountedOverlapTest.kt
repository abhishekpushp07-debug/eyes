package studio.ui.testkit.audit

import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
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
internal class MountedOverlapTest {
    @Test
    fun onlyIntersectingLinesReportBothNodesInTheirObservationAndRoot() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val host = LinearLayout(owner.get()).apply { orientation = LinearLayout.VERTICAL }
            val separate = host.addPair(SHIFT)
            val overlap = host.addPair(ZERO)
            owner.get().setContentView(host)
            shadowOf(Looper.getMainLooper()).idle()
            val spec = MeasureSpec.makeMeasureSpec(WINDOW, MeasureSpec.EXACTLY)
            host.measure(spec, spec)
            host.layout(ZERO, ZERO, WINDOW, WINDOW)

            val reports = mutableListOf<String>()
            val audit = JourneyAudit(setOf(STAGE), host.resources.configuration.fontScale)
            audit.reportOverlap = { reports.add(it) }
            // Both pairs have intersecting control bounds. The first pair's lines are separated.
            val (upper, lower) = separate.visibleNodes().textPair()
            assertFalse(upper.line().overlaps(lower.line()))
            audit.observe(STAGE, separate, dark = true)
            assertTrue(reports.isEmpty())
            audit.observe(STAGE, host, dark = true)
            val report = reports.single()
            val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
            val issue = checkNotNull(failure.message).lines().single()
            assertReportedPair(overlap, report, issue)
        }
    }

    private fun assertReportedPair(
        overlap: ComposeView,
        report: String,
        issue: String,
    ) {
        val nodes = overlap.visibleNodes()
        val (earlier, later) = nodes.textPair()
        assertTrue("text${later.id} overlaps text${earlier.id} " in issue)
        assertTrue("overlap=text${later.id},text${earlier.id} root=1 observation=2" in report)
        val viewport = nodes.single { SemanticsProperties.VerticalScrollAxisRange in it.config }
        assertEquals(INSET.toFloat(), viewport.boundsInRoot.top)
        assertTrue(earlier.line().overlaps(later.line()))
        assertTrue(listOf(earlier, later).any { it.size.height > it.boundsInRoot.height })
        assertTrue(earlier.boundsInRoot != later.boundsInRoot)
        for ((prefix, node) in listOf("first" to later, "second" to earlier)) {
            assertTrue("$prefix.ordinal=${nodes.indexOf(node)} " in report)
            assertTrue("$prefix.placed=true" in report)
            assertTrue("$prefix.clip.dp=${node.boundsInRoot.fields()}" in report)
            assertTrue("$prefix.line.dp=${node.line().fields()}" in report)
            assertTrue("$prefix.viewport.dp=${viewport.boundsInRoot.fields()}" in report)
        }
        assertTrue("noticeInset=unknown paintOrder=unknown" in report)
        assertFalse(listOf(UNDER, OVER, STAGE).any { it in report })
        assertFalse(listOf(UNDER, OVER).any { it in issue })
    }

    private fun LinearLayout.addPair(shift: Int): ComposeView =
        ComposeView(context).also { view ->
            view.id = View.generateViewId()
            addView(view, WINDOW, PANEL)
            view.setContent {
                Column {
                    Spacer(Modifier.height(INSET.dp))
                    Column(Modifier.size(WINDOW.dp, VIEWPORT.dp).verticalScroll(rememberScrollState())) {
                        Box {
                            BasicText(UNDER, Modifier.size(WIDE.dp, PANEL.dp).clickable {})
                            val lower = Modifier.offset(y = shift.dp).size(PANEL.dp, SHIFT.dp)
                            BasicText(OVER, lower.clickable {})
                        }
                    }
                }
            }
        }

    private fun ComposeView.visibleNodes(): List<SemanticsNode> =
        (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(false).filter { !it.boundsInRoot.isEmpty }

    private fun List<SemanticsNode>.textPair(): List<SemanticsNode> {
        val pair = filter { SemanticsActions.GetTextLayoutResult in it.config }
        assertEquals(PAIR, pair.size)
        assertTrue(pair.first().boundsInRoot.overlaps(pair.last().boundsInRoot))
        return pair
    }

    private fun SemanticsNode.line(): Rect {
        val layouts = mutableListOf<TextLayoutResult>()
        val read = checkNotNull(config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action)
        assertTrue(read(layouts))
        return with(layouts.single()) {
            assertEquals(SINGLE, lineCount)
            Rect(getLineLeft(ZERO), getLineTop(ZERO), getLineRight(ZERO), getLineBottom(ZERO))
                .translate(positionInRoot)
                .intersect(boundsInRoot)
        }
    }

    private fun Rect.fields(): String = "$left,$top,$width,$height"

    private companion object {
        const val ZERO = 0
        const val SINGLE = 1
        const val PAIR = 2
        const val WINDOW = 256
        const val PANEL = 128
        const val WIDE = 192
        const val SHIFT = 48
        const val VIEWPORT = 96
        const val INSET = 16
        const val STAGE = "SyntheticCanary"
        const val UNDER = "UnderCanary"
        const val OVER = "OverCanary"
    }
}
