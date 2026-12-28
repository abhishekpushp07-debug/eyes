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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.gesture.SwipeTarget
import studio.apps.chat.gesture.replyBubble
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun ComposeView.playButton() =
    mediaNodes(merged = true).single {
        "Play" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    }

@Suppress("MagicNumber") // Synthetic viewport and clip distance.
@Composable
private fun clippedVoice(
    cut: () -> Int,
    content: @Composable () -> Unit,
) {
    val target = SwipeTarget(SwipeReply(false, {}, { false }) {}, false) { false }
    Box(Modifier.size(263.dp, 240.dp).clipToBounds()) {
        Box(Modifier.offset { IntOffset(0, -cut()) }) {
            withMessageActions({ true }) {
                target.replyBubble("Reply", false, {}) { Box(Modifier.messageBounds()) { content() } }
            }
        }
    }
}

@Suppress("MagicNumber") // Synthetic 2× viewport, clip distances, playback rate and duration.
internal fun SessionVoiceTest.RecordingVoice.checkVoicePress(
    controls: ComposeView.() -> List<() -> Boolean>,
    content: @Composable () -> Unit,
) {
    val cut = mutableIntStateOf(36)
    withConversation(ChatViewport(412, 915, 2f), { clippedVoice({ cut.intValue }, content) }) { view ->
        val child = view.playButton()
        assertEquals(20f, child.boundsInWindow.height)
        assertEquals(44f, child.touchBoundsInRoot.height)
        val reply = view.mediaNodes().single { SemanticsActions.CustomActions in it.config }
        assertFalse(reply.config[SemanticsActions.CustomActions].single().action())
        assertTrue(checkNotNull(child.config[SemanticsActions.OnClick].action)())
        val saved = view.controls()
        val held = TimelineFinger(view, child.boundsInRoot.center)
        cut.intValue = 80
        view.settleChat()
        assertTrue(view.playButton().boundsInRoot.isEmpty)
        assertFalse(view.timelineText("Spoken words").boundsInRoot.isEmpty)
        val retired = saved + view.controls()
        retired.forEach { assertFalse(it()) }
        cut.intValue = 0
        view.settleChat()
        held.lift()
        val restored = view.playButton()
        assertEquals(child.id, restored.id)
        assertEquals(48f, restored.boundsInWindow.height)
        assertEquals(48f, restored.touchBoundsInRoot.height)
        retired.forEach { assertFalse(it()) }
        assertEquals(listOf("clip"), toggles)
        assertTrue(rates.isEmpty())
        assertTrue(seeks.isEmpty())
        view.controls().forEach { assertTrue(it()) }
        assertEquals(listOf("clip", "clip"), toggles)
        assertEquals(listOf(1.5f), rates)
        assertEquals(listOf(30_000L), seeks)
        TimelineFinger(view, restored.boundsInRoot.center).lift()
        assertEquals(listOf("clip", "clip", "clip"), toggles)
        assertEquals(listOf(1.5f), rates)
        assertEquals(listOf(30_000L), seeks)
    }
}
