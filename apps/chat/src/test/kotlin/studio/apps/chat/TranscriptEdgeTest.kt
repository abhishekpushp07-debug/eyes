package studio.apps.chat

import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TranscriptEdgeTest : EdgePlacementFixture("Sample line\n".repeat(26)) {
    @Test
    fun tapRevealsThenCollapsesATranscriptTallerThanHistory() = reveal(useAction = false)

    @Test
    fun readerRevealsThenCollapsesATranscriptTallerThanHistory() = reveal(useAction = true)

    override fun ComposeView.settleHistory() {
        val root = getChildAt(0) as RootForTest
        repeat(6) {
            settleChat(8)
            root.measureAndLayoutForTest()
        }
    }

    private fun reveal(useAction: Boolean) =
        checkPlacement(74f, scale = 2f, voice = true) { label, source ->
            val state = SemanticsProperties.StateDescription

            fun toggle() = mediaNodes(merged = true).single { it.config.getOrNull(state) == "Expanded" }

            fun scrollBy(delta: Float) {
                val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
                assertTrue(scroll(0f, delta))
                settleHistory()
            }

            val history = timelineNode().boundsInRoot
            assertTrue(source.size.height > history.height)
            scrollBy(source.size.height - source.boundsInRoot().height)
            val full = toggle().boundsInRoot
            val original = checkNotNull(toggle().config[SemanticsActions.OnClick].action)
            scrollBy(history.top - full.bottom - 1f)
            assertTrue(toggle().boundsInRoot.isEmpty)
            scrollBy(21f)
            assertEquals(20f, toggle().boundsInRoot.height)
            assertEquals(history.height, source.boundsInRoot().height)
            assertFalse(original())

            val stale = checkNotNull(corner(label).config[SemanticsActions.OnClick].action)
            scrollBy(1f)
            assertEquals(21f, toggle().boundsInRoot.height)
            assertFalse(stale())
            val button = corner(label)
            val hit = button.touchBoundsInRoot
            assertTrue(hit.width >= 48f && hit.height >= 48f)
            assertEquals(hit, hit.intersect(history))
            assertFalse(hit.overlaps(source.boundsInRoot()))
            val show = checkNotNull(button.config[SemanticsActions.OnClick].action)
            if (useAction) assertTrue(show()) else TimelineFinger(this, hit.center).lift()
            settleHistory()
            assertFalse(show())
            assertTrue(corners(label).isEmpty())
            assertNoQuote()

            val restored = toggle()
            assertEquals(full.height, restored.boundsInRoot.height)
            assertTrue(restored.touchBoundsInRoot.width >= 48f && restored.touchBoundsInRoot.height >= 48f)
            assertTrue(restored.config[SemanticsProperties.Text].any { it.text == "Transcript" })
            if (useAction) {
                assertTrue(checkNotNull(restored.config[SemanticsActions.OnClick].action)())
            } else {
                TimelineFinger(this, restored.boundsInRoot.center).lift()
            }
            layoutChat()
            // Collapsing a long caption can unplace its row in a reverse list.
            assertTrue(mediaNodes(merged = true).any { it.config.getOrNull(state) == "Collapsed" })
        }
}
