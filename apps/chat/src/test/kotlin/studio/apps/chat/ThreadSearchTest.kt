package studio.apps.chat

import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.LocalSearchCoverage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ThreadSearchTest {
    @Test
    fun moreOpensOnlyThisChatAndBackRetiresItsSearch() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val before = time.director.state.value
            val opened = mutableListOf<ThreadId?>()
            var closed = false
            val graph =
                InstalledChat(time.director, episode.title, episode.pack) { thread, _ ->
                    LocalSearchCoverage.current?.invoke()
                    DisposableEffect(thread) {
                        opened.add(thread)
                        onDispose { closed = true }
                    }
                }
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val route = episode.route()
            graph.host.use { host ->
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, host) }
                }) { view ->
                    checkActions(view, graph, episode.thread, opened) { closed }
                }
            }
            time.advanceUntilIdle()
            assertEquals(before.committedInputs, time.director.state.value.committedInputs)
        }
    }

    @Test
    fun aMinimizedSearchAllowsDwellWhileItsExpandedScrimCancelsIt() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val session = time.director
            session.intent(Intent.Focus(episode.context))
            time.advanceUntilIdle()
            val expanded = mutableStateOf(true)
            val graph =
                InstalledChat(session, episode.title, episode.pack) { _, _ ->
                    if (expanded.value) checkNotNull(LocalSearchCoverage.current).invoke()
                }
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val route = episode.route()
            graph.host.use { host ->
                withConversation(content = {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, host) }
                }) { view ->
                    val more = host.lex.text(LexKeys.CHAT_MORE)
                    val search = host.lex.text(LexKeys.CHAT_SEARCH_THREAD)
                    assertTrue(view.searchInThread(more, search).invoke())
                    view.settleChat(FULL_DWELL)
                    time.advanceUntilIdle()
                    assertNull(session.state.value.readThrough[episode.thread])
                    expanded.value = false
                    view.layoutChat()
                    view.settleChat(FULL_DWELL)
                    time.advanceUntilIdle()
                    val incoming =
                        session.state.value.view
                            .items(episode.context)
                            .single()
                    assertEquals(incoming.seq, session.state.value.readThrough[episode.thread])
                }
            }
        }
    }

    private fun MediaSessionFixture.route(): AppRoute {
        val source = cast.threads.single()
        return AppRoute(source.host, thread)
    }

    private fun checkActions(
        view: ComposeView,
        graph: InstalledChat,
        thread: ThreadId,
        opened: List<ThreadId?>,
        closed: () -> Boolean,
    ) {
        val more = graph.host.lex.text(LexKeys.CHAT_MORE)
        val search = graph.host.lex.text(LexKeys.CHAT_SEARCH_THREAD)
        val action = view.searchInThread(more, search)
        assertTrue(action())
        view.layoutChat()
        assertEquals(thread, opened.single())
        (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        view.layoutChat()
        assertTrue(closed())
        assertFalse(action())
        view.layoutChat()
        assertEquals(thread, opened.single())
        val stale = view.searchInThread(more, search)
        graph.host.close()
        assertTrue(stale())
        view.layoutChat()
        assertEquals(thread, opened.single())
    }

    private fun ComposeView.searchInThread(
        more: String,
        search: String,
    ): () -> Boolean {
        val button = chatNodes().single { it.chatLabel() == more }
        assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
        settleChat(OPEN_MENU)
        return WindowInspector
            .getGlobalWindowViews()
            .filterIsInstance<ViewGroup>()
            .flatMap { window ->
                val root = window.getChildAt(FIRST) as? RootForTest ?: return@flatMap emptyList()
                root.measureAndLayoutForTest()
                val nodes = root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
                nodes.mapNotNull { node ->
                    val labels = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                    if (labels.none { it.text == search }) return@mapNotNull null
                    node.config.getOrNull(SemanticsActions.OnClick)?.action
                }
            }.single()
    }

    private companion object {
        const val OPEN_MENU = 2
        const val FIRST = 0
        const val FULL_DWELL = 22
    }
}
