package studio.ui.testkit.audit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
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
internal class MountedPlacementTest {
    @Test
    fun onlyAPlacedPaneCanHideTheOverlapBehindIt() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            val show = mutableStateOf(true)
            view.setContent {
                Layout(content = {
                    BasicText("First")
                    BasicText("Second")
                    Box(Modifier.semantics { paneTitle = "Panel" }) { BasicText("Inside") }
                }) { children, constraints ->
                    val loose = constraints.copy(minWidth = ZERO, minHeight = ZERO)
                    val (first, second, pane) = children.map { it.measure(loose) }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        first.place(ZERO, ZERO)
                        second.place(ZERO, ZERO)
                        // Keep the pane measured and composed. Omit only its placement.
                        if (show.value) pane.place(ZERO, ZERO)
                    }
                }
            }
            val reports = mutableListOf<String>()
            val audit = JourneyAudit(setOf(STAGE), view.resources.configuration.fontScale)
            audit.reportOverlap = { reports.add(it) }
            val initial = view.observe(audit, placed = true)
            assertTrue(reports.isEmpty())
            show.value = false
            assertEquals(initial, view.observe(audit, placed = false))
            val (first, second) = initial
            assertTrue("overlap=text$second,text$first root=0 observation=2 " in reports.single())
            show.value = true
            assertEquals(initial, view.observe(audit, placed = true))
            assertEquals(SINGLE, reports.size)
            val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
            val issue = checkNotNull(failure.message).lines().single()
            assertTrue("text$second overlaps text$first " in issue, issue)
        }
    }

    private fun ComposeView.observe(
        audit: JourneyAudit,
        placed: Boolean,
    ): List<Int> {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idle()
        val spec = MeasureSpec.makeMeasureSpec(WINDOW, MeasureSpec.EXACTLY)
        measure(spec, spec)
        layout(ZERO, ZERO, WINDOW, WINDOW)
        val root = getChildAt(ZERO) as RootForTest
        root.measureAndLayoutForTest()
        val nodes = root.semanticsOwner.getAllSemanticsNodes(false)
        val pane = nodes.single { SemanticsProperties.PaneTitle in it.config }
        assertTrue(!pane.boundsInRoot.isEmpty)
        assertEquals(placed, pane.layoutInfo.isPlaced)
        val labels = nodes.filter { SemanticsActions.GetTextLayoutResult in it.config }
        val inside = labels.single { it.parent?.id == pane.id }
        val (first, second) = labels.filter { it.id != inside.id }
        assertTrue(first.localLine().overlaps(second.localLine()))
        audit.observe(STAGE, this, dark = true)
        return listOf(first.id, second.id, pane.id, inside.id)
    }

    private fun SemanticsNode.localLine(): Rect {
        assertTrue(layoutInfo.isPlaced)
        assertEquals(Offset.Zero, boundsInRoot.topLeft)
        val results = mutableListOf<TextLayoutResult>()
        assertTrue(checkNotNull(config[SemanticsActions.GetTextLayoutResult].action)(results))
        return with(results.single()) {
            assertEquals(SINGLE, lineCount)
            Rect(getLineLeft(ZERO), getLineTop(ZERO), getLineRight(ZERO), getLineBottom(ZERO))
        }
    }

    private companion object {
        const val ZERO = 0
        const val SINGLE = 1
        const val WINDOW = 256
        const val STAGE = "PaneCanary"
    }
}
