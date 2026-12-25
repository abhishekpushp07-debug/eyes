package studio.apps.chat

import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.node.RootForTest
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
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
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
