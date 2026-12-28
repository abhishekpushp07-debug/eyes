package studio.apps.chat

import android.view.accessibility.AccessibilityNodeInfo
import android.view.inspector.WindowInspector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntOffset
import androidx.core.view.allViews
import studio.engine.director.DirectorMode
import studio.engine.query.mediaPreview
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal fun List<SemanticsNode>.menuButton(label: String): SemanticsNode =
    single { node ->
        val text = node.config.getOrNull(SemanticsProperties.Text)
        text?.firstOrNull()?.text == label
    }

@Suppress("MagicNumber") // Installed mdpi conversation with less than one target of history exposed.
internal class LockedReveal : EdgePlacementFixture() {
    private val words = Lexicons.defaults

    fun check() =
        withPlacement(22f, neighbor = null, scale = 1.3f, voice = false) { _, source, chat ->
            shift.value = IntOffset(0, height - timelineNode().boundsInRoot.top.toInt() - 47)
            settleChat(36)
            assertEquals(47f, timelineNode().boundsInWindow.height)
            openMore()
            val former = menuReply().clickAction()
            chat.session.intent(Intent.Focus(null))
            chat.time.advance(0)
            assertFalse(former())
            settleChat(36)
            val before = chat.session.state.value
            assertEquals(DirectorMode.WAITING_FOCUS, before.director.mode)
            val original = lockedOwner(source, 22f)
            val saved = original.config[SemanticsActions.CustomActions].single().action
            val firstOptions = checkDisabled(original)
            val earlier = popupNodes(this).menuButton(words.text(LexKeys.CHAT_EARLIER_MESSAGE)).clickAction()
            assertTrue(earlier())
            settleChat(36)
            assertFalse(earlier())
            val revealed = lockedOwner(source, 47f)
            assertEquals(original.id, revealed.id)
            val retained = revealed.config[SemanticsActions.CustomActions].single().action
            openMore()
            checkDisabled(revealed)
            val stale = listOf(former, saved, retained, earlier) + firstOptions
            assertTrue(stale.none { it() })
            assertNoQuote()
            chat.time.checkHistoryUnchanged(before)
            chat.session.intent(Intent.Focus(chat.fixture.context))
            chat.time.advance(0)
            assertTrue(stale.none { it() })
            settleChat(36)
            assertTrue(stale.none { it() })
            assertNoQuote()
            checkFreshQuote(chat)
        }

    private fun ComposeView.lockedOwner(
        source: LayoutCoordinates,
        visible: Float,
    ): SemanticsNode {
        val node = clippedReply(photoMenuLabels.first(), timelineNode().boundsInRoot.top)
        assertEquals(source.boundsInRoot(), node.boundsInRoot)
        assertEquals(visible, node.boundsInWindow.height)
        assertEquals(visible, node.touchBoundsInRoot.intersect(node.boundsInRoot).height)
        assertFalse(node.config[SemanticsActions.CustomActions].single().action())
        return node
    }

    private fun SemanticsNode.target() {
        assertTrue(layoutInfo.isPlaced && computeEffectiveAlpha() > 0f)
        val touch = touchBoundsInRoot.intersect(boundsInRoot)
        assertTrue(boundsInWindow.width >= 48f && boundsInWindow.height >= 48f)
        assertTrue(touch.width >= 48f && touch.height >= 48f)
    }

    private fun SemanticsNode.clickAction(): () -> Boolean {
        target()
        assertFalse(SemanticsProperties.Disabled in config)
        return assertNotNull(config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.openMore() {
        val more = chatNodes().single { it.chatLabel() == words.text(LexKeys.CHAT_MORE) }
        more.target()
        TimelineFinger(this, more.boundsInRoot.center).lift()
        layoutChat()
    }

    private fun ComposeView.menuReply() = popupNodes(this).menuButton(photoMenuLabels.first())

    private fun ComposeView.checkDisabled(owner: SemanticsNode): List<() -> Boolean> {
        val image =
            mediaNodes(true).single {
                it.layoutInfo.isPlaced && it.positionInRoot == owner.positionInRoot &&
                    it.config.isMergingSemanticsOfDescendants && SemanticsProperties.Text in it.config
            }
        assertEquals(owner.boundsInRoot, image.boundsInRoot)
        assertFalse(SemanticsActions.OnClick in image.config || SemanticsActions.OnLongClick in image.config)
        val reply = menuReply()
        reply.target()
        assertTrue(SemanticsProperties.Disabled in reply.config)
        assertFalse(SemanticsActions.OnClick in reply.config)
        val description = reply.config[SemanticsProperties.Text].last().text
        assertTrue(description.isNotBlank() && description != photoMenuLabels.first())
        assertEquals(image.chatLabel(), description)
        val popup = WindowInspector.getGlobalWindowViews().single { it !== rootView }
        val provider = assertNotNull(popup.allViews.single { it is RootForTest }.accessibilityNodeProvider)
        assertFalse(provider.performAction(reply.id, AccessibilityNodeInfo.ACTION_CLICK, null))
        assertNoQuote()
        return photoMenuLabels.drop(1).map { label ->
            val option = popupNodes(this).menuButton(label)
            assertEquals(description, option.config[SemanticsProperties.Text].last().text)
            option.clickAction()
        }
    }

    private fun ComposeView.checkFreshQuote(chat: TimelinePassage) {
        val frame = chat.session.state.value
        assertEquals(chat.fixture.context, frame.director.focus)
        val photo = chat.items.single { it is Item.Bubble && it.body is Body.Media }
        val preview = assertNotNull(frame.view.mediaPreview(chat.fixture.thread, photo, chat.fixture.words))
        val fresh = menuReply().clickAction()
        assertTrue(fresh())
        assertFalse(fresh())
        shift.value = IntOffset.Zero
        settleChat(36)
        assertFalse(fresh())
        assertEquals(1, chatNodes().count { it.chatLabel() == words.text(LexKeys.LIVE_QUOTE_DISMISS) })
        assertEquals(1, chatTexts().count { it == preview.text })
    }
}
