package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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

@Suppress("MagicNumber")
internal fun MediaSessionFixture.checkHistoryFocus(
    pack: EpisodePack,
    clip: ComposeView.(String) -> SemanticsNode,
) {
    playing(pack).use { time ->
        val chat = TimelinePassage(this, time, pack)
        chat.session.intent(Intent.SetPace(Pace.INSTANT))
        chat.open()
        chat.until { it.director.ready?.text == "Ready" }
        chat.readThrough(chat.items.size)
        chat.mount(ChatViewport(412, 915, 1.3f), reduced = true, anchors = EvidenceAnchors()) { view, graph ->
            val session = chat.session
            session.intent(Intent.Focus(null))
            time.advance(0)
            view.settleChat()
            val before = session.state.value
            before.checkWaitingForFocus()
            val notice = before.director.notices.single()
            assertEquals(context, notice.context)
            view.pressFreshReveal(graph.host.lex, clip)
            time.advance(0)
            val revealed = session.state.value
            revealed.checkWaitingForFocus()
            assertEquals(before.director.notices, revealed.director.notices)
            before.checkReadingState(revealed)
            session.intent(Intent.Focus(context))
            time.advance(0)
            view.settleChat()
            val focused = session.state.value.director
            assertEquals(context, focused.focus)
            assertTrue(focused.notices.isEmpty())
            view.pressFreshReveal(graph.host.lex, clip)
            time.advance(0)
            val after = session.state.value
            assertEquals(focused.notices, after.director.notices)
            assertEquals(context, after.director.focus)
            before.checkReadingState(after)
        }
    }
}

@Suppress("MagicNumber")
private fun ComposeView.pressFreshReveal(
    words: Lexicon,
    clip: ComposeView.(String) -> SemanticsNode,
) {
    val source = clip(words.text(LexKeys.LIVE_REPLY_ACTION))
    val top = source.boundsInRoot.top
    assertTrue(source.layoutInfo.isPlaced && source.computeEffectiveAlpha() > 0f)
    assertEquals(21f, source.boundsInRoot.height)
    val show = words.text(LexKeys.MEDIA_SHOW_IN_CHAT)
    val button = chatNodes().single { it.chatLabel() == show && it.boundsInRoot.top == top }
    assertTrue(button.layoutInfo.isPlaced && button.computeEffectiveAlpha() > 0f)
    assertEquals(Role.Button, button.config[SemanticsProperties.Role])
    assertFalse(SemanticsProperties.Disabled in button.config)
    val hit = button.touchBoundsInRoot
    assertTrue(hit.width >= 48f && hit.height >= 48f)
    assertEquals(button.boundsInRoot, hit)
    assertFalse(hit.overlaps(source.touchBoundsInRoot))
    val activate = checkNotNull(button.config[SemanticsActions.OnClick].action)
    assertTrue(activate())
    settleChat()
    val full = mediaNodes(true).single { it.id == source.id }
    assertTrue(full.layoutInfo.isPlaced && full.computeEffectiveAlpha() > 0f)
    assertEquals(top, full.boundsInRoot.top)
    assertEquals(56f, full.boundsInRoot.height)
    assertEquals(full.boundsInRoot, full.touchBoundsInRoot)
    assertFalse(activate())
}

private fun SessionState.checkReadingState(after: SessionState) {
    assertEquals(committedInputs, after.committedInputs)
    assertEquals(readThrough, after.readThrough)
    assertEquals(viewState.readThrough, after.viewState.readThrough)
}

private fun SessionState.checkWaitingForFocus() {
    assertNull(director.focus)
    assertEquals(DirectorMode.WAITING_FOCUS, director.mode)
    assertFalse(director.locked)
    assertNull(director.gate)
    assertNull(director.ending)
}
