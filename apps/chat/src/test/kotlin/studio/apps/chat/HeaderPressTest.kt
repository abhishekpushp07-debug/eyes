package studio.apps.chat

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.IntOffset
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HeaderPressTest : EdgePlacementFixture() {
    private val words = Lexicons.defaults

    private fun ComposeView.more() = chatNodes().single { it.chatLabel() == words.text(LexKeys.CHAT_MORE) }

    private fun SemanticsNode.click() = checkNotNull(config[SemanticsActions.OnClick].action)

    @Test
    fun aPartialHeaderRetiresMoreBeforeRecomposition() =
        checkPlacement { _, _ ->
            val top = -more().boundsInRoot.top.toInt()

            fun place(height: Int) {
                shift.value = IntOffset(0, top + height - 48)
                Snapshot.sendApplyNotifications()
                captureChat().recycle()
                assertEquals(height.toFloat(), more().boundsInWindow.height)
            }

            place(48)
            settleChat()
            val finger = TimelineFinger(this, more().boundsInRoot.center)
            val full = more().click()
            place(46)
            assertFalse(full())
            place(48)
            assertFalse(full())
            finger.lift()
            settleChat()
            assertTrue(popupNodes(this).isEmpty())
            place(46)
            settleChat()
            val clipped = more().click()
            place(48)
            assertFalse(clipped())
            place(46)
            assertFalse(clipped())
            settleChat()
            assertTrue(more().click()())
            layoutChat()
            assertTrue(popupNodes(this).menuButton(words.text(LexKeys.CHAT_SEARCH_THREAD)).layoutInfo.isPlaced)
        }

    private fun SemanticsNode.assertTarget() {
        assertTrue(layoutInfo.isPlaced && computeEffectiveAlpha() == 1f)
        assertTrue(boundsInWindow.width >= 48f && boundsInWindow.height >= 48f)
        assertTrue(touchBoundsInRoot.width >= 48f && touchBoundsInRoot.height >= 48f)
    }

    @Test
    fun aClearCornerRevealsTheSameTextWithoutAHeader() {
        reveal(1.3f, 21f)
        reveal(2f, 14f)
    }

    private fun reveal(
        scale: Float,
        cut: Float,
    ) {
        shift.value = IntOffset.Zero
        val body = "A longer note with a unique ending so its reply can be identified"
        checkPlacement(cut, Body.Text(body), scale) { label, _ ->
            val top = timelineNode().boundsInRoot.top
            val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
            assertTrue(scroll(0f, top + cut - messageNode(body).boundsInRoot.bottom))
            settleChat(36)
            shift.value = IntOffset(0, -top.toInt())
            settleChat(36)
            assertTrue(more().boundsInWindow.isEmpty)
            val node = messageNode(body)
            assertEquals(cut, node.boundsInWindow.height)
            val original = clippedReply(photoMenuLabels.first(), timelineNode().boundsInRoot.top)
            assertEquals(node.id, original.id)
            val retained = original.config[SemanticsActions.CustomActions].single().action
            val edge = corner(label)
            edge.assertTarget()
            assertFalse(edge.touchBoundsInRoot.overlaps(original.touchBoundsInRoot))
            assertNoQuote()
            if (scale == 1.3f) TimelineFinger(this, edge.boundsInRoot.center).lift() else assertTrue(edge.click()())
            settleChat(36)
            val fresh = messageNode(body)
            assertFalse(retained())
            assertEquals(node.id, fresh.id)
            fresh.assertTarget()
            assertNoQuote()
            assertTrue(fresh.config[SemanticsActions.CustomActions].single().action())
            settleChat(36)
            val quote = timelineText(body)
            assertTrue(SemanticsActions.OnClick in quote.config)
            val dismiss = chatNodes().single { it.chatLabel() == words.text(LexKeys.LIVE_QUOTE_DISMISS) }
            assertTrue(dismiss.boundsInRoot.center.y in quote.boundsInRoot.top..quote.boundsInRoot.bottom)
        }
    }
}
