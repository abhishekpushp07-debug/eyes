package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ANNOUNCEMENT_WINDOW_MS
import studio.apps.chat.composer.IncomingAnnouncements
import studio.apps.chat.composer.SpeakerWords
import studio.apps.chat.timeline.SpokenRows
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ContactKind
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class SpokenRowsTest {
    @Test
    fun revealedVoiceSpeaksAfterItsWindowAndSkipsHistoryReplayAndThePlayer() {
        val episode = MediaSessionFixture(voice = true)
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val active = assertNotNull(graph.host.chatPlayback())
            val words = SpeakerWords(episode.cast, episode.words)
            val player =
                episode.cast.contacts
                    .single { it.kind == ContactKind.ME }
                    .id
            val peer =
                episode.cast.contacts
                    .single { it.kind == ContactKind.PERSON }
                    .name
            val spoken = mutableListOf<String>()
            val queue = IncomingAnnouncements(episode.words, spoken::add)
            val feed = SpokenRows(active, episode.thread, words, player)
            val history =
                time.director.state.value.view
                    .items(episode.context)
            assertFalse(feed.display(history, queue, START))
            graph.host.intent(Intent.Play(Input.Send))
            time.advanceUntilIdle()
            val latest =
                time.director.state.value.view
                    .items(episode.context)
            assertTrue(feed.display(latest, queue, START))
            assertFalse(feed.display(latest, queue, START))
            queue.advance(ANNOUNCEMENT_WINDOW_MS.dec(), true)
            assertTrue(spoken.isEmpty())
            queue.advance(ANNOUNCEMENT_WINDOW_MS, true)
            assertEquals(listOf("$peer · Recorded later"), spoken)
            assertFalse(feed.display(history, queue, ANNOUNCEMENT_WINDOW_MS))
            assertTrue(feed.display(latest, queue, ANNOUNCEMENT_WINDOW_MS))
            assertFalse(feed.display(history, queue, ANNOUNCEMENT_WINDOW_MS))
            queue.advance(ANNOUNCEMENT_WINDOW_MS + ANNOUNCEMENT_WINDOW_MS, true)
            assertEquals(listOf("$peer · Recorded later"), spoken)
        }
    }

    @Test
    fun installedPhotoProvidesTheSameReplyPreviewWithoutASwipe() {
        val episode = MediaSessionFixture()
        episode.playing().use { time ->
            episode.unlock(time)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            val route =
                AppRoute(
                    episode.cast.threads
                        .single()
                        .host,
                    episode.thread,
                )
            val plugin = ChatPlugins.forTitle(episode.title).single { it.kind == "chat" }
            val initial = time.director.state.value
            withConversation(content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(route, graph.host) }
            }) { view ->
                view.settleChat(FRAMES)
                view.layoutChat()
                val actions = view.chatNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
                val reply = actions.single { it.label == "Reply to this message" }
                val before = view.chatTexts().count { "Blue sky" in it }
                assertTrue(reply.action())
                view.layoutChat()
                assertEquals(before.inc(), view.chatTexts().count { "Blue sky" in it })
                assertEquals(initial, time.director.state.value)
            }
        }
    }

    private companion object {
        const val FRAMES = 24
        const val START = 0L
    }
}
