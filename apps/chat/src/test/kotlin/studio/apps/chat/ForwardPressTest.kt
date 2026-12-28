package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.replyBubble
import studio.apps.chat.media.ForwardCard
import studio.apps.chat.media.ForwardTarget
import studio.apps.chat.media.forwardPreview
import studio.apps.chat.timeline.forwardedMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val CLIP_HEIGHT = 320

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Synthetic mdpi viewport and clip distances.
internal class ForwardPressTest {
    @Test
    fun visibleLabelCannotKeepTheForwardedCardActive() {
        val source = ForwardTarget("source", 7L)
        val card = ForwardCard.Bundle("Source", 1, source)
        val opened = mutableListOf<ForwardTarget>()
        val offset = mutableIntStateOf(0)
        withConversation(ChatViewport(412, 915, 2f), {
            clippedForward({ offset.intValue }, card) { opened.add(it) }
        }) { view ->
            val full = view.card()
            val edge = CLIP_HEIGHT - full.boundsInRoot.top.toInt()
            offset.intValue = edge - 20
            view.settleChat()
            val partial = view.partialCard()
            val saved = view.open()
            assertTrue(saved())
            val held = TimelineFinger(view, partial.boundsInRoot.center)
            offset.intValue = edge
            view.settleChat()
            assertTrue(view.card().boundsInWindow.isEmpty)
            assertEquals(48f, view.card().touchBoundsInRoot.height)
            assertFalse(view.reply().boundsInWindow.isEmpty)
            val hidden = view.open()
            assertFalse(saved())
            assertFalse(hidden())
            offset.intValue = edge - 20
            view.settleChat()
            held.lift()
            assertEquals(partial.id, view.card().id)
            assertFalse(saved())
            assertFalse(hidden())
            offset.intValue = 0
            view.settleChat()
            view.checkFreshOpens(source, opened)
        }
    }

    private fun ComposeView.checkFreshOpens(
        source: ForwardTarget,
        opened: List<ForwardTarget>,
    ) {
        assertTrue(card().boundsInWindow.height >= 48f)
        assertTrue(card().touchBoundsInRoot.height >= 48f)
        assertEquals(listOf(source), opened)
        assertTrue(open()())
        assertEquals(listOf(source, source), opened)
        TimelineFinger(this, card().boundsInRoot.center).lift()
        assertEquals(listOf(source, source, source), opened)
    }

    private fun ComposeView.partialCard(): SemanticsNode {
        val child = card()
        val raw = mediaNodes().single { SemanticsActions.OnClick in it.config }
        assertEquals(raw.id, child.id)
        assertFalse(SemanticsActions.OnLongClick in raw.config)
        assertFalse(SemanticsActions.CustomActions in raw.config)
        assertEquals(20f, child.boundsInWindow.height)
        assertEquals(48f, child.touchBoundsInRoot.height)
        assertTrue(child.id != reply().id)
        assertFalse(reply().config[SemanticsActions.CustomActions].single().action())
        return child
    }

    private fun ComposeView.card() = mediaNodes(true).single { SemanticsActions.OnClick in it.config }

    private fun ComposeView.open() = checkNotNull(card().config[SemanticsActions.OnClick].action)

    private fun ComposeView.reply() = mediaNodes().single { SemanticsActions.CustomActions in it.config }

    @Composable
    private fun clippedForward(
        offset: () -> Int,
        card: ForwardCard.Bundle,
        open: (ForwardTarget) -> Unit,
    ) {
        val target = SwipeTarget(SwipeReply(false, {}, { false }) {}, false) { false }
        Box {
            Box(Modifier.size(300.dp, CLIP_HEIGHT.dp).clipToBounds()) {
                Box(Modifier.offset { IntOffset(0, offset()) }) {
                    withMessageActions({ true }) {
                        target.replyBubble("Reply", false, {}) {
                            forwardedMessage("Forwarded", false, Modifier.messageBounds()) {
                                forwardPreview(card, { card.visible(true) { emptySequence() } }, open)
                            }
                        }
                    }
                }
            }
        }
    }
}
