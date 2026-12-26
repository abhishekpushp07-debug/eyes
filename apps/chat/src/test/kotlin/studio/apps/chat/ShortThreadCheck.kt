// Fixed operations, frame counts and mdpi boundaries in the mounted chat fixture.
@file:Suppress("MagicNumber")

package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.shell.LocalPhoneFrame
import studio.ui.phone.shell.PhoneFrameTag
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal fun MediaSession.withAlertPhone(
    demo: TitlePack,
    graph: InstalledChat,
    viewport: ChatViewport,
    record: ((PhoneFrameTag?) -> Unit)? = null,
    check: (ComposeView, Lexicon) -> Unit,
) {
    val plugins = Plugins(ChatPlugins.forTitle(demo), listOf(ExchangeSheet))
    val phone = PhoneInstallation(director, demo, plugins, clock) { graph.services }
    graph.host.use { host ->
        withConversation(viewport, {
            StudioTheme(demo.manifest.phone, reduceMotion = true) {
                CompositionLocalProvider(LocalPhoneFrame provides record) {
                    StoryPhone(phone, { null }, emit = {}, leave = {})
                }
            }
        }) { view -> check(view, host.lex) }
    }
}

internal fun MediaSession.checkShortThread(
    demo: TitlePack,
    pack: EpisodePack,
    scale: Float,
) {
    val thread = prepareUnread()
    val other = demo.cast.threads.single { it.id != thread }
    val graph = InstalledChat(director, demo, pack)
    withAlertPhone(demo, graph, ChatViewport(412, 680, scale)) { view, words ->
        view.settleChat(20)
        view.checkHistorySpace(words, this, thread)
        view.openPersonalAlert("${demo.manifest.phone.battery}%")
        advance(0)
        view.settleChat(36)
        assertEquals(other.id, director.state.value.viewState.openThread)
    }
}

private fun ComposeView.checkHistorySpace(
    words: Lexicon,
    time: MediaSession,
    thread: ThreadId,
) {
    val before = time.director.state.value
    val banner = messageNode("Arrival").boundsInRoot
    val unread = "↓ " + ChatStrings(words).divider(2)
    val chip = timelineText(unread).boundsInRoot
    val send = words.text(LexKeys.LIVE_SEND)
    val gap = height - messageNode(send).touchBoundsInRoot.bottom
    val row = messageNode("History row #10.")
    val start = row.positionInRoot.y
    val limit = timelineNode().boundsInRoot.height.toInt() - 48
    assertTrue(limit > 0 && banner.height > 0 && chip.height > 0)
    for (cut in listOf(limit, limit + 1)) {
        setPadding(0, 0, 0, cut)
        layoutChat()
        val list = timelineNode().boundsInRoot
        val footer = timelineText(unread).boundsInRoot
        assertEquals(chip.height, footer.height)
        assertEquals(footer.top, list.bottom)
        assertEquals(gap, height - cut - messageNode(send).touchBoundsInRoot.bottom)
        if (cut == limit) {
            assertEquals(banner, messageNode("Arrival").boundsInRoot)
            assertEquals(banner.bottom, list.top)
            assertEquals(48f, list.height)
        } else {
            assertEquals(banner.top, list.top)
            assertEquals(47f + banner.height, list.height)
            assertTrue(chatNodes().none { it.layoutInfo.isPlaced && it.chatLabel()?.contains("Arrival") == true })
        }
        settleChat(6)
        time.advance(0)
        assertEquals(list, timelineNode().boundsInRoot)
        assertEquals(row.id, messageNode("History row #10.").id)
        assertEquals(start - cut, messageNode("History row #10.").positionInRoot.y)
        val after = time.director.state.value
        assertEquals(before.viewState.scroll[thread], after.viewState.scroll[thread])
        assertEquals(before.readThrough, after.readThrough)
        assertEquals(before.viewState.readThrough, after.viewState.readThrough)
        assertEquals(before.committedInputs, after.committedInputs)
    }
}

private fun ComposeView.openPersonalAlert(battery: String) {
    val start = timelineText(battery).boundsInRoot.center
    val finger = TimelineFinger(this, start)
    repeat(2) { finger.moveBy((height - paddingBottom - start.y) * 0.375f) }
    finger.lift()
    settleChat(36)
    val row =
        chatNodes().single {
            it.layoutInfo.isPlaced && !it.boundsInRoot.isEmpty &&
                it.config.contains(SemanticsActions.OnClick) && it.chatLabel()?.contains("Arrival") == true
        }
    assertTrue(row.touchBoundsInRoot.height >= 48f)
    TimelineFinger(this, row.boundsInRoot.center).lift()
}

private fun MediaSession.prepareUnread(): ThreadId {
    val frame = director.state.value
    val thread = checkNotNull(frame.viewState.openThread)
    val rows = frame.view.items(OpContext.InThread(thread))
    val anchor = ScrollAnchor(rows[10].seq, 13)
    val read = rows[15].seq
    director.intent(Intent.Read(thread, read, frame.playback))
    director.intent(Intent.Scroll(thread, anchor, frame.playback, 40))
    advance(0)
    val ready = director.state.value
    assertEquals(anchor, ready.viewState.scroll[thread])
    assertEquals(read, ready.readThrough[thread])
    assertEquals(read, ready.viewState.readThrough[thread])
    return thread
}

internal fun MediaSession.checkCoveredChip(
    demo: TitlePack,
    pack: EpisodePack,
) {
    val thread = prepareUnread()
    val graph = InstalledChat(director, demo, pack)
    var page: PhoneFrameTag? = null
    withAlertPhone(demo, graph, ChatViewport(412, 680, 1.3f), { page = it }) { view, words ->
        view.checkUnread(this, "↓ " + ChatStrings(words).divider(2), thread) { page }
    }
}

private fun ComposeView.checkUnread(
    time: MediaSession,
    label: String,
    thread: ThreadId,
    page: () -> PhoneFrameTag?,
) {
    settleChat(36)
    time.advance(0)
    val before = time.director.state.value
    val banner = messageNode("Arrival").boundsInRoot
    val position = messageNode("History row #10.").positionInRoot
    val axis = timelineNode().config[SemanticsProperties.VerticalScrollAxisRange]
    val start = axis.value()
    val chip = timelineText(label)
    val held = assertNotNull(chip.config[SemanticsActions.OnClick].action)
    assertTrue(start > 0f && chip.layoutInfo.isPlaced && chip.computeEffectiveAlpha() > 0f)
    assertEquals(PhoneFrameTag(PhoneFrameTag.Screen.CHAT, null), page())
    openNotifications()
    assertFalse(held())
    repeat(36) {
        settleChat(1)
        mediaNodes(false)
        assertEquals(start, axis.value())
    }
    verifyShade(page())
    assertFalse(held())
    time.checkReading(before, thread)
    (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
    settleChat(36)
    assertEquals(PhoneFrameTag(PhoneFrameTag.Screen.CHAT, null), page())
    assertFalse(held())
    assertEquals(position, messageNode("History row #10.").positionInRoot)
    assertEquals(banner, messageNode("Arrival").boundsInRoot)
    assertEquals(start, timelineNode().config[SemanticsProperties.VerticalScrollAxisRange].value())
    time.checkReading(before, thread)
    assertTrue(timelineText(label).config[SemanticsActions.OnClick].action?.invoke() == true)
    settleChat(36)
    assertEquals(0f, timelineNode().config[SemanticsProperties.VerticalScrollAxisRange].value())
    assertFalse(label in chatTexts())
}

private fun ComposeView.openNotifications() {
    val notifications =
        mediaNodes(true)
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .single { it.label == "Notifications" }
    assertTrue(notifications.action())
    assertFalse(notifications.action())
}

private fun ComposeView.verifyShade(page: PhoneFrameTag?) {
    assertEquals(PhoneFrameTag(PhoneFrameTag.Screen.CHAT, PhoneFrameTag.Surface.SHADE), page)
    val arrival =
        mediaNodes(true).single {
            it.chatLabel()?.contains("Arrival") == true &&
                it.config.getOrNull(SemanticsActions.OnClick)?.action != null
        }
    assertTrue(arrival.layoutInfo.isPlaced && !arrival.boundsInRoot.isEmpty)
}

private fun MediaSession.checkReading(
    before: SessionState,
    thread: ThreadId,
) {
    advance(0)
    val current = director.state.value
    assertEquals(before.viewState.scroll[thread], current.viewState.scroll[thread])
    assertEquals(before.readThrough, current.readThrough)
    assertEquals(before.viewState.readThrough, current.viewState.readThrough)
    assertEquals(before.committedInputs, current.committedInputs)
    assertEquals(before.director.notices, current.director.notices)
    assertEquals(before.director.focus, current.director.focus)
    assertEquals(before.director.mode, current.director.mode)
}
