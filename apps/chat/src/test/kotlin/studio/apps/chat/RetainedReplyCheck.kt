package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

// Match the installed attachment and clipped viewport in SearchEntryTest.
@Suppress("MagicNumber")
internal fun MediaSessionFixture.checkRetainedReply(
    pack: EpisodePack,
    clip: ComposeView.(String) -> SemanticsNode,
) {
    playing(pack).use { time ->
        val chat = TimelinePassage(this, time, pack)
        chat.session.intent(Intent.SetPace(Pace.INSTANT))
        chat.open()
        chat.until { it.director.ready?.text == "Ready" }
        chat.readThrough(chat.items.size)
        val before = chat.session.state.value
        chat.mount(ChatViewport(412, 915, 1.3f), reduced = true, anchors = EvidenceAnchors()) { view, graph ->
            val reply = graph.host.lex.text(LexKeys.LIVE_REPLY_ACTION)
            val dismiss = graph.host.lex.text(LexKeys.LIVE_QUOTE_DISMISS)
            val clipped = view.clip(reply)
            assertTrue(clipped.layoutInfo.isPlaced)
            val retained = clipped.config[SemanticsActions.CustomActions].single { it.label == reply }
            view.scrollUntilUnplaced(clipped.id)
            assertFalse(retained.action())
            view.settleChat()
            assertFalse(dismiss in view.visibleLabels())

            val restored = view.clip(reply)
            assertTrue(restored.layoutInfo.isPlaced)
            val current = restored.config[SemanticsActions.CustomActions].single { it.label == reply }
            assertTrue(current.action())
            view.settleChat()
            val close = view.messageNode(dismiss)
            assertTrue(close.layoutInfo.isPlaced && close.computeEffectiveAlpha() > 0f)
            assertEquals(before.committedInputs, chat.session.state.value.committedInputs)
            assertEquals(before.readThrough, chat.session.state.value.readThrough)
        }
    }
}

// Catch the first frame where the lazy list retains the same node and its old bounds after unplacement.
@Suppress("MagicNumber")
private fun ComposeView.scrollUntilUnplaced(id: Int) {
    val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
    assertTrue(scroll(0f, -44f))
    repeat(45) {
        settleChat(1)
        val node = mediaNodes(merged = true).single { it.id == id }
        if (!node.layoutInfo.isPlaced) {
            assertFalse(node.boundsInRoot.isEmpty)
            assertTrue(node.computeEffectiveAlpha() > 0f)
            return
        }
    }
    fail("The clipped attachment remained placed throughout the scroll")
}
