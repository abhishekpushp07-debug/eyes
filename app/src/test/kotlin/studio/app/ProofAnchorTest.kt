package studio.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class ProofAnchorTest {
    @get:Rule val frames = ActivityFrames()

    private var unrelatedScrolls = ZERO
    private var picked = ZERO

    @Test
    fun jumpsFromOlderDuplicateToTheLiveMessageInTheReverseList() {
        mounted(OLDER) { view -> view.verifyTarget() }
    }

    @Test
    fun visibleTextCannotStandInForAMissingKeyOrMismatchedBody() {
        mounted(ZERO) { view ->
            assertFailsWith<IllegalStateException> { view.anchor(MISSING, WORDS) }
            assertFailsWith<IllegalStateException> { view.anchor(TARGET, "Absent") }
            view.verifyTarget()
        }
    }

    private fun ComposeView.anchor(
        seq: Int,
        words: String,
    ): SemanticsNode = proofAnchor(seq, words, { sliceNodes() }, ATTACH) { frames.step() }

    private fun ComposeView.verifyTarget() {
        val row = anchor(TARGET, WORDS)
        val list = sliceNodes().single { SemanticsActions.ScrollToIndex in it.config }
        assertFalse(row.boundsInWindow.isEmpty)
        assertTrue(list.boundsInWindow.contains(row.boundsInWindow.center))
        assertEquals(ZERO, picked)
        val action = row.config[SemanticsActions.CustomActions].single()
        assertEquals(ATTACH, action.label)
        assertTrue(action.action())
        assertEquals(TARGET, picked)
    }

    private fun mounted(
        first: Int,
        verify: (ComposeView) -> Unit,
    ) {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
            val view = ComposeView(activity.get())
            val list = LazyListState(first, ZERO)
            activity.get().setContentView(view)
            view.setContent { Timeline(list) }
            repeat(SETTLE) { frames.step() }
            val nodes = view.sliceNodes()
            val firstScroll = nodes.first { SemanticsActions.ScrollBy in it.config }
            assertTrue(OTHER in firstScroll.labels())
            assertEquals(first, list.firstVisibleItemIndex)
            assertTrue(nodes.any { WORDS in it.labels() && !it.boundsInWindow.isEmpty })
            verify(view)
            assertEquals(ZERO, unrelatedScrolls)
        }
    }

    @Composable
    private fun Timeline(list: LazyListState) {
        Column {
            val unrelated =
                Modifier.semantics {
                    scrollBy { _, _ ->
                        unrelatedScrolls++
                        true
                    }
                    customActions = listOf(CustomAccessibilityAction(ATTACH) { false })
                }
            BasicText(OTHER, unrelated)
            LazyColumn(Modifier.height(VIEWPORT.dp), state = list, reverseLayout = true) {
                items(COUNT, key = ::rowKey) { index -> Bubble(index) }
            }
        }
    }

    private fun rowKey(index: Int): Long {
        val seq = NEWEST - index
        return if (index > OLDER) Int.MIN_VALUE.toLong() - seq else seq.toLong()
    }

    @Composable
    private fun Bubble(index: Int) {
        val seq = NEWEST - index
        val label = if (index == FLAG) "Flag" else ATTACH
        val action =
            CustomAccessibilityAction(label) {
                picked = seq
                true
            }
        val bubble = Modifier.height(ROW.dp).semantics { customActions = listOf(action) }
        Box(bubble) {
            BasicText(if (seq == TARGET || index == OLDER || index == FLAG) WORDS else "Message")
        }
    }

    private companion object {
        const val ATTACH = "Attach"
        const val WORDS = "Same text"
        const val OTHER = "Unrelated $WORDS"
        const val NEWEST = 80
        const val TARGET = 78
        const val MISSING = 90
        const val FLAG = 3
        const val OLDER = 48
        const val COUNT = 60
        const val VIEWPORT = 240
        const val ROW = 60
        const val SETTLE = 4
        const val ZERO = 0
    }
}
