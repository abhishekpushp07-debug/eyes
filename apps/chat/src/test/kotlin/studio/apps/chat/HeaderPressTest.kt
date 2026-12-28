package studio.apps.chat

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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

    @Test
    fun compactTextGetsAFullTargetBeforeMoreCanTakeOver() {
        reveal(1.3f, 21f, "Short note")
        reveal(1.3f, 21f, "Short note", 46)
    }

    private fun ComposeView.align(
        body: String,
        cut: Float,
        header: Int,
    ): Int {
        val top = timelineNode().boundsInRoot.top
        val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
        assertTrue(scroll(0f, top + cut - messageNode(body).boundsInRoot.bottom))
        settleChat(36)
        val full = -more().boundsInRoot.top.toInt()
        shift.value = IntOffset(0, if (header == 0) -top.toInt() else full + header - 48)
        settleChat(36)
        if (header == 0) assertTrue(more().boundsInWindow.isEmpty)
        assertEquals(header.toFloat(), more().boundsInWindow.height)
        return full
    }

    @Test
    fun compactTextCanRecoverWhenMoreClipsAfterReveal() {
        val body = "Short note"
        checkPlacement(21f, Body.Text(body)) { label, _ ->
            val full = align(body, 21f, 48)
            more().assertTarget()
            assertEquals(21f, messageNode(body).boundsInWindow.height)
            assertTrue(corner(label).click()())
            settleChat(36)
            assertEquals(38f, messageNode(body).boundsInWindow.height)
            assertFalse(SemanticsActions.CustomActions in messageNode(body).config)
            assertTrue(corners(label).isEmpty())
            shift.value = IntOffset(0, full - 2)
            settleChat(36)
            assertEquals(46f, more().boundsInWindow.height)
            val direct = messageNode(body)
            assertEquals(38f, direct.boundsInWindow.height)
            val root = Rect(0f, 0f, width.toFloat(), height.toFloat())
            val frame = timelineNode().boundsInRoot.intersect(root)
            assertEquals(43f, direct.touchBoundsInRoot.intersect(frame).height)
            val reply = direct.config[SemanticsActions.CustomActions].single().action
            val hold = checkNotNull(direct.config[SemanticsActions.OnLongClick].action)
            val obsolete = corner(label).click()
            for (offset in listOf(full, full - 2)) {
                shift.value = IntOffset(0, offset)
                Snapshot.sendApplyNotifications()
                captureChat().recycle()
                assertFalse(obsolete() || reply() || hold())
            }
            settleChat(36)
            recover(body, label, frame)
        }
    }

    private fun ComposeView.recover(
        body: String,
        label: String,
        frame: Rect,
    ) {
        val corner = corner(label)
        corner.assertTarget()
        val reveal = corner.click()
        assertTrue(reveal())
        assertFalse(reveal())
        settleChat(36)
        assertTrue(corners(label).isEmpty())
        val fresh = messageNode(body)
        fresh.assertTarget()
        assertEquals(48f, fresh.touchBoundsInRoot.intersect(frame).height)
        assertNoQuote()
        assertTrue(fresh.config[SemanticsActions.CustomActions].single().action())
        settleChat(36)
        assertQuote(body)
    }

    private fun ComposeView.recut(
        body: String,
        fullHeader: Int,
        reply: () -> Boolean,
    ) {
        val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
        assertTrue(scroll(0f, timelineNode().boundsInRoot.top + 21f - messageNode(body).boundsInRoot.bottom))
        settleChat(36)
        assertFalse(reply())
        val direct = messageNode(body)
        assertEquals(21f, direct.boundsInWindow.height)
        assertEquals(38, direct.size.height)
        val clipped = direct.config[SemanticsActions.CustomActions].single().action
        shift.value = IntOffset(0, fullHeader)
        settleChat(36)
        assertFalse(clipped())
        assertFalse(SemanticsActions.CustomActions in messageNode(body).config)
        more().assertTarget()
        assertTrue(more().click()())
        layoutChat()
        val button =
            popupNodes(this).single { node ->
                val text = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                text.any { it.text.startsWith(photoMenuLabels.first()) } && text.any { body in it.text }
            }
        button.assertTarget()
        assertTrue(button.click()())
    }

    private fun reveal(
        scale: Float,
        cut: Float,
        body: String = "A longer note with a unique ending so its reply can be identified",
        header: Int = 0,
    ) {
        shift.value = IntOffset.Zero
        checkPlacement(cut, Body.Text(body), scale) { label, _ ->
            val full = align(body, cut, header)
            val node = messageNode(body)
            assertEquals(cut, node.boundsInWindow.height)
            val original = clippedReply(photoMenuLabels.first(), timelineNode().boundsInRoot.top)
            assertEquals(node.id, original.id)
            val retained = original.config[SemanticsActions.CustomActions].single().action
            val hold = checkNotNull(original.config[SemanticsActions.OnLongClick].action)
            val edge = corner(label)
            edge.assertTarget()
            assertFalse(edge.touchBoundsInRoot.overlaps(original.touchBoundsInRoot))
            assertNoQuote()
            if (scale == 1.3f) TimelineFinger(this, edge.boundsInRoot.center).lift() else assertTrue(edge.click()())
            settleChat(36)
            val fresh = messageNode(body)
            assertFalse(retained())
            assertFalse(hold())
            assertEquals(node.id, fresh.id)
            fresh.assertTarget()
            val root = Rect(0f, 0f, width.toFloat(), height.toFloat())
            val hit = fresh.touchBoundsInRoot.intersect(root).intersect(timelineNode().boundsInRoot)
            assertTrue(hit.width >= 48f && hit.height >= 48f)
            assertNoQuote()
            val reply = fresh.config[SemanticsActions.CustomActions].single().action
            if (header == 0) assertTrue(reply()) else recut(body, full, reply)
            settleChat(36)
            assertQuote(body)
        }
    }

    private fun ComposeView.assertQuote(body: String) {
        val quote = timelineText(body)
        assertTrue(SemanticsActions.OnClick in quote.config)
        val dismiss = chatNodes().single { it.chatLabel() == words.text(LexKeys.LIVE_QUOTE_DISMISS) }
        assertTrue(dismiss.boundsInRoot.center.y in quote.boundsInRoot.top..quote.boundsInRoot.bottom)
    }
}
