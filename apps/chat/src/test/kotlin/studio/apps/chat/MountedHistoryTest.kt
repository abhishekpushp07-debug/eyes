package studio.apps.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.readTick
import studio.engine.session.TitleSession
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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

    @Test
    fun anOldOwnMessageCarriesTheReadTicksInTheChatAndInTheList() {
        val people = episode.cast.contacts.associateBy { it.kind }
        val me = people.getValue(ContactKind.ME).id
        val peer = people.getValue(ContactKind.PERSON).id
        for (route in listOf(AppRoute(chat.host, chat.id), AppRoute(chat.host))) {
            assertTrue(readMarks(route, listOf(peer, me)) > readMarks(route, listOf(peer)), "$route")
        }
    }

    /** The pixels close to the blue of the read ticks. */
    private fun readMarks(
        route: AppRoute,
        senders: List<ContactId>,
    ): Int {
        val entries =
            senders.mapIndexed { index, sender ->
                SeedEntry(index - senders.size.toLong(), chat.id, StoryInstant(index.toLong()), sender, "Old $index")
            }
        val seeded = title.copy(seeds = SeedHistory(entries))
        var blue = UNSET_COLOR
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, seeded, episode.pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time: MediaSession ->
            time.advance(INITIAL_TIME_MS)
            val graph = InstalledChat(time.director, seeded, episode.pack)
            val plugin = ChatPlugins.forTitle(seeded).single { it.kind == "chat" }
            withConversation(content = {
                StudioTheme {
                    val surface = if (route.thread == null) Studio.colors.surface0 else Studio.colors.bubbleOut
                    val tick = Studio.colors.readTick(surface)
                    SideEffect { blue = tick.toArgb() }
                    plugin.Screen(route, graph.host)
                }
            }) { view ->
                view.settleChat()
                val shot = view.captureChat()
                val pixels = IntArray(shot.width * shot.height)
                shot.getPixels(pixels, FIRST_PIXEL, shot.width, FIRST_PIXEL, FIRST_PIXEL, shot.width, shot.height)
                blue = pixels.count { pixel -> near(pixel, blue) }
            }
        }
        return blue
    }

    private companion object {
        const val INCOMING = 1
        const val EARLIER = 212
        const val UNSET_COLOR = 0
        const val INITIAL_TIME_MS = 0L
        const val FIRST_PIXEL = 0
    }
}
