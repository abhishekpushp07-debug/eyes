package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.TitleSession
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ir.SeedHistory
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MountedHistoryTest {
    private val episode = MediaSessionFixture()
    private val chat = episode.cast.threads.single()
    private val old =
        ThreadDef(chat.id, chat.written, chat.kind, chat.title, chat.host, chat.members, preexisting = true)
    private val title =
        episode.title.copy(
            cast = Cast(episode.cast.contacts, listOf(old)),
            seeds = SeedHistory(emptyList(), mapOf(chat.id to EARLIER)),
            lexicon = episode.title.lexicon + (LexKeys.CHAT_EARLIER to "History · {count}"),
        )

    @Test
    fun theEarlierCountUsesTitleWordingAndCannotExpandOrRaiseUnread() {
        val time: MediaSession =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, episode.pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            episode.unlock(time)
            val session = time.director
            val graph = InstalledChat(session, title, episode.pack)
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            val route = AppRoute(chat.host, chat.id)
            assertEquals(INCOMING, plugin.badge(session.state.value))
            withConversation(content = {
                StudioTheme { plugin.Screen(route, graph.host) }
            }) { view ->
                val label =
                    view.chatNodes().single { node ->
                        node.config
                            .getOrNull(SemanticsProperties.Text)
                            .orEmpty()
                            .any { it.text == "History · 212" }
                    }
                assertFalse(label.config.contains(SemanticsActions.OnClick))
                assertFalse(label.config.contains(SemanticsActions.OnLongClick))
                assertEquals(
                    INCOMING,
                    session.state.value.view
                        .items(episode.context)
                        .size,
                )
            }
        }
    }

    private companion object {
        const val INCOMING = 1
        const val EARLIER = 212
    }
}
