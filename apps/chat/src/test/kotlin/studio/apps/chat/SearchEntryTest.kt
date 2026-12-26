package studio.apps.chat

import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.SearchScope
import studio.apps.chat.list.searchControl
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.EvidenceAnchors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SearchEntryTest {
    @Test
    fun freeSearchRequiresAVisibleConversationAndAnAttachedUnlockedPlayback() {
        val episode = MediaSessionFixture(voice = true)
        episode.playing().use { time ->
            time.advance(0L)
            val session = time.director
            val graph = InstalledChat(session, episode.title, episode.pack) { _, _ -> }
            assertFalse(graph.services.canSearch(graph.host, null))
            episode.unlock(time)
            val before = session.state.value.committedInputs
            assertTrue(graph.services.canSearch(graph.host, null))
            assertTrue(graph.services.canSearch(graph.host, episode.thread))
            assertFalse(graph.services.canSearch(graph.host, ThreadId("unavailable")))
            graph.host.close()
            assertFalse(graph.services.canSearch(graph.host, episode.thread))
            assertEquals(before, session.state.value.committedInputs)
        }
    }

    @Test
    fun requiresSurfaceAndStoryAvailability() {
        val requests = mutableListOf<SearchScope>()
        val disabled = SearchEntry(false, requests::add, "Later")
        assertFalse(disabled.open(SearchScope.All))
        assertFalse(SearchEntry(true, null, "Later").enabled)
        withConversation(content = { searchControl(disabled, SearchScope.All, "Search") {} }) { view ->
            val button = view.chatNodes().single { it.chatLabel() == "Later" }
            assertTrue(button.config.getOrNull(SemanticsProperties.Disabled) != null)
        }
        val enabled = SearchEntry(true, requests::add, "Later")
        val thread = SearchScope.Thread(ThreadId("sample"))
        assertTrue(enabled.open(SearchScope.All))
        assertTrue(enabled.open(thread))
        assertEquals(listOf(SearchScope.All, thread), requests)
    }

    @Test
    fun installedConversationOptionsShowTheUnavailableSearchAndItsReason() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val chat = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val route =
                AppRoute(
                    episode.cast.threads
                        .single()
                        .host,
                    episode.thread,
                )
            InstalledChat(time.director, episode.title, episode.pack).host.use { host ->
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { chat.Screen(route, host) }
                }) { view ->
                    val more = view.chatNodes().single { it.chatLabel() == host.lex.text(LexKeys.CHAT_MORE) }
                    assertTrue(more.boundsInRoot.width >= 48f && more.boundsInRoot.height >= 48f)
                    assertTrue(more.config[SemanticsActions.OnClick].action?.invoke() == true)
                    view.layoutChat()
                    val search = host.lex.text(LexKeys.CHAT_SEARCH_THREAD)
                    val hint = host.lex.text(LexKeys.CHAT_SEARCH_LATER)
                    val option = popupNodes(view).single { search in it.labels() }
                    assertTrue(hint in option.labels())
                    assertTrue(option.config.contains(SemanticsProperties.Disabled))
                    assertNull(option.config.getOrNull(SemanticsActions.OnClick))
                }
            }
        }
    }

    @Test
    fun moreCanRevealClippedTextWithoutMovingTheThreadOnOpen() {
        val fixture = MediaSessionFixture()
        val pack = scrollableThread(fixture)
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            chat.until { it.director.ready?.text == "Ready" }
            chat.readThrough(chat.items.size)
            val before = chat.session.state.value.committedInputs
            chat.mount(reduced = true, anchors = EvidenceAnchors()) { view, graph ->
                val words = view.clipUpperText()
                val clipped = view.messageNode(words).boundsInRoot
                val lex = graph.host.lex
                val more = view.chatNodes().single { it.chatLabel() == lex.text(LexKeys.CHAT_MORE) }
                TimelineFinger(view, more.boundsInRoot.center).lift()
                view.layoutChat()
                val option = popupNodes(view).single { lex.text(LexKeys.MEDIA_SHOW_IN_CHAT) in it.labels() }
                assertTrue(lex.text(LexKeys.CHAT_EARLIER_MESSAGE) in option.labels())
                assertTrue(option.boundsInRoot.width >= 48f && option.boundsInRoot.height >= 48f)
                assertEquals(clipped, view.messageNode(words).boundsInRoot)
                val show = checkNotNull(option.config[SemanticsActions.OnClick].action)
                assertTrue(show())
                assertFalse(show())
                view.settleChat()
                assertTrue(view.messageNode(words).boundsInRoot.height >= 48f)
                assertEquals(before, chat.session.state.value.committedInputs)
            }
        }
    }

    @Test
    fun moreRevealsTheSameClippedAttachmentOnlyOnRequest() {
        val fixture = MediaSessionFixture()
        val pack = scrollableThread(fixture, attachment = true)
        fixture.playing(pack).use { time ->
            val chat = TimelinePassage(fixture, time, pack)
            chat.session.intent(Intent.SetPace(Pace.INSTANT))
            chat.open()
            chat.until { it.director.ready?.text == "Ready" }
            chat.readThrough(chat.items.size)
            val before = chat.session.state.value
            chat.mount(ChatViewport(412, 915, 1.3f), reduced = true, anchors = EvidenceAnchors()) { view, graph ->
                val lex = graph.host.lex
                val reply = lex.text(LexKeys.LIVE_REPLY_ACTION)
                val clipped = view.clipAttachment(reply)
                val beforeMenu = clipped.boundsInRoot
                val more = view.chatNodes().single { it.chatLabel() == lex.text(LexKeys.CHAT_MORE) }
                TimelineFinger(view, more.boundsInRoot.center).lift()
                view.layoutChat()
                val option = popupNodes(view).single { lex.text(LexKeys.CHAT_EARLIER_MESSAGE) in it.labels() }
                assertTrue(option.boundsInRoot.height >= 48f)
                assertEquals(beforeMenu, view.attachment(reply).boundsInRoot)
                val show = checkNotNull(option.config[SemanticsActions.OnClick].action)
                assertTrue(show())
                assertFalse(show())
                view.settleChat()
                val revealed = view.attachment(reply)
                assertEquals(clipped.id, revealed.id)
                assertTrue(revealed.touchBoundsInRoot.height >= 48f)
                view.checkEdgeReveal(reply, lex.text(LexKeys.MEDIA_SHOW_IN_CHAT))
                assertEquals(before.committedInputs, chat.session.state.value.committedInputs)
                assertEquals(before.readThrough, chat.session.state.value.readThrough)
            }
        }
    }

    @Test
    fun unplacedAttachmentRejectsARetainedReply() {
        val fixture = MediaSessionFixture()
        fixture.checkRetainedReply(scrollableThread(fixture, attachment = true)) { clipAttachment(it) }
    }

    @Test
    fun historyDoesNotRequireComposerFocus() {
        val fixture = MediaSessionFixture()
        fixture.checkHistoryFocus(scrollableThread(fixture, attachment = true)) { clipAttachment(it) }
    }

    private fun ComposeView.checkEdgeReveal(
        reply: String,
        show: String,
    ) {
        val clipped = clipAttachment(reply)
        val edge = chatNodes().single { it.chatLabel() == show && it.boundsInRoot.top == clipped.boundsInRoot.top }
        assertTrue(edge.boundsInRoot.height >= 48f && edge.boundsInRoot.width >= 48f)
        assertEquals(edge.boundsInRoot, edge.touchBoundsInRoot)
        assertFalse(edge.touchBoundsInRoot.overlaps(clipped.touchBoundsInRoot))
        val press = checkNotNull(edge.config[SemanticsActions.OnClick].action)
        TimelineFinger(this, edge.boundsInRoot.center).lift()
        settleChat()
        val revealed = attachment(reply)
        assertEquals(clipped.id, revealed.id)
        assertEquals(56f, revealed.boundsInRoot.height)
        assertEquals(revealed.boundsInRoot, revealed.touchBoundsInRoot)
        assertFalse(press())
    }

    private fun ComposeView.attachment(reply: String): SemanticsNode =
        mediaNodes(merged = true).single { node ->
            !node.boundsInRoot.isEmpty && SemanticsActions.OnLongClick !in node.config &&
                node.config
                    .getOrNull(SemanticsActions.CustomActions)
                    .orEmpty()
                    .any { it.label == reply }
        }

    private fun ComposeView.clipAttachment(reply: String): SemanticsNode {
        settleChat()
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollToIndex].action)(8))
        layoutChat()
        val top = timelineNode().boundsInRoot.top
        val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
        assertTrue(scroll(0f, top + 21f - attachment(reply).boundsInRoot.bottom))
        settleChat(38)
        val node = attachment(reply)
        assertEquals(top, node.boundsInRoot.top)
        assertEquals(21f, node.touchBoundsInRoot.height)
        return node
    }

    private fun scrollableThread(
        fixture: MediaSessionFixture,
        attachment: Boolean = false,
    ): EpisodePack {
        val sender =
            fixture.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val player =
            fixture.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val steps =
            buildList {
                add(Op.Enter(fixture.context))
                repeat(30) {
                    val text = Body.Text("Check the upper edge\nLine $it.")
                    val body = if (attachment && it == 14) Body.Media("attachment") else text
                    add(Op.Say(sender, body))
                }
                add(Op.Say(player, Body.Text("Ready")))
                add(Op.Lock("Done", true))
            }
        return EpisodePack(fixture.pack.header, steps, emptyList()).withHashes()
    }

    private fun ComposeView.clipUpperText(): String {
        settleChat()
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollToIndex].action)(10))
        settleChat()
        val top = timelineNode().boundsInRoot.top
        val row =
            mediaNodes(merged = true)
                .filter {
                    it.boundsInRoot.top > top && it.boundsInRoot.height >= 48f &&
                        SemanticsActions.OnLongClick in it.config
                }.minBy { it.boundsInRoot.top }
        val words = checkNotNull(row.chatLabel())
        val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
        assertTrue(scroll(0f, top + 17f - row.boundsInRoot.bottom))
        settleChat(36)
        val clip = messageNode(words).boundsInRoot
        assertEquals(top, clip.top)
        assertEquals(17f, clip.height)
        return words
    }

    private fun SemanticsNode.labels(): List<String> =
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun popupNodes(screen: View): List<SemanticsNode> {
        val nodes = mutableListOf<SemanticsNode>()

        fun visit(node: SemanticsNode) {
            nodes.add(node)
            node.children.forEach(::visit)
        }

        fun inspect(view: View) {
            if (view is RootForTest) {
                view.measureAndLayoutForTest()
                visit(view.semanticsOwner.rootSemanticsNode)
            } else if (view is ViewGroup) {
                for (i in 0 until view.childCount) inspect(view.getChildAt(i))
            }
        }
        WindowInspector.getGlobalWindowViews().filter { it !== screen.rootView }.forEach(::inspect)
        return nodes
    }
}
