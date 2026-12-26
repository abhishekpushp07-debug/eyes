package studio.app

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.components.StudioLazyColumn
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class InterruptedAnchorTest {
    @get:Rule val frames = ActivityFrames()

    private val history = mutableStateOf(LazyListState())
    private val other = LazyListState()
    private val placePane = mutableStateOf(true)

    @Test
    fun aShortThreadOrAbsentKeyDeclinesWithoutAdvancingTheClock() {
        mounted(SHORT) { root ->
            assertEquals("$COUNTS matching=0 range=none", decline(root, MISSING))
            assertEquals("$COUNTS matching=1 range=0.0 current=0.0", decline(root, NEWEST))
            assertEquals(ZERO to ZERO, position())
        }
    }

    @Test
    fun aVisiblePanePreventsScrollingTheBackgroundList() {
        mounted(LONG, pane = true) { root ->
            assertEquals("pane", decline(root, NEWEST))
            assertEquals(ZERO to ZERO, position())
        }
    }

    @Test
    fun aRetainedPaneWithOldBoundsDoesNotHideThePlacedHistory() {
        mounted(LONG, pane = true) { root ->
            fun pane() = root.sliceNodes().single { SemanticsProperties.PaneTitle in it.config }

            val id = pane().id
            assertEquals("pane", decline(root, NEWEST))
            placePane.value = false
            settle()
            val retained = pane()
            assertEquals(id, retained.id)
            assertFalse(retained.layoutInfo.isPlaced)
            assertFalse(retained.boundsInWindow.isEmpty || retained.boundsInRoot.isEmpty)
            assertTrue(retained.computeEffectiveAlpha() > NO_SHIFT)
            val cursor = InterruptedTimeline(NEWEST, { root.sliceNodes() }) { frames.step() }
            assertTrue(cursor.readOlder())
            assertTrue(position().first > ZERO)
            cursor.verify()
            cursor.latest()
            assertEquals(ZERO to ZERO, position())
        }
    }

    private fun decline(
        root: View,
        seq: Int,
    ): String {
        val cursor = InterruptedTimeline(seq, { root.sliceNodes() }) { error("Advanced on decline") }
        assertFalse(cursor.readOlder())
        return cursor.diagnosis
    }

    @Test
    fun restoredHistoryRequiresTheSamePositiveOffsetInTheMatchingList() {
        mounted(LONG) { root ->
            val cursor = InterruptedTimeline(NEWEST, { root.sliceNodes() }) { frames.step() }
            assertTrue(cursor.readOlder())
            val saved = position()
            assertTrue(saved.first > ZERO)
            restore(saved.first.inc() to saved.second)
            assertFailsWith<IllegalStateException> { cursor.verify() }
            restore(saved)
            cursor.verify()
            cursor.latest()
            assertEquals(ZERO to ZERO, position())
        }
    }

    private fun mounted(
        count: Int,
        pane: Boolean = false,
        inspect: (View) -> Unit,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            val view = ComposeView(activity.get())
            activity.get().setContentView(view)
            view.setContent {
                Column {
                    if (pane) retainedPane()
                    other.rows(LONG, OTHER, ROW)
                    key(history.value) { history.value.rows(count, NEWEST, VIEWPORT) }
                }
            }
            settle()
            val root = activity.get().window.decorView
            val lists = root.sliceNodes().filter { SemanticsActions.ScrollToIndex in it.config }
            assertEquals(BOTH, lists.size)
            val list =
                lists.single {
                    it.config.getOrNull(SemanticsProperties.IndexForKey)?.invoke(NEWEST.toLong()) == ZERO
                }
            val axis = list.config[SemanticsProperties.VerticalScrollAxisRange]
            assertTrue(axis.reverseScrolling)
            assertEquals(count == LONG, axis.maxValue() > NO_SHIFT)
            inspect(root)
            assertEquals(ZERO, other.firstVisibleItemIndex)
            assertEquals(ZERO, other.firstVisibleItemScrollOffset)
        }
    }

    @Composable
    private fun retainedPane() {
        Layout(content = { BasicText(TYPE, Modifier.semantics { paneTitle = TYPE }) }) { items, bounds ->
            val pane = items.single().measure(bounds)
            layout(pane.width, pane.height) {
                if (placePane.value) pane.place(ZERO, ZERO)
            }
        }
    }

    @Composable
    private fun LazyListState.rows(
        count: Int,
        newest: Int,
        height: Int,
    ) {
        StudioLazyColumn(reverseLayout = true, modifier = Modifier.height(height.dp)) {
            items(count, { newest - it.toLong() }, { TYPE }) { BasicText(TYPE, Modifier.height(ROW.dp)) }
        }
    }

    private fun position(): Pair<Int, Int> =
        with(history.value) {
            firstVisibleItemIndex to firstVisibleItemScrollOffset
        }

    private fun restore(point: Pair<Int, Int>) {
        history.value = LazyListState(point.first, point.second)
        settle()
    }

    private fun settle() = repeat(FRAMES) { frames.step() }

    private companion object {
        const val ZERO = 0
        const val BOTH = 2
        const val TYPE = "Bubble"
        const val COUNTS = "vertical=2 reverse=2 keyed=2"
        const val SHORT = 6
        const val LONG = 32
        const val NEWEST = 100
        const val OTHER = 300
        const val MISSING = 999
        const val ROW = 60
        const val VIEWPORT = 711
        const val FRAMES = 8
    }
}
