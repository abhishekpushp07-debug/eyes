package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.SearchScope
import studio.apps.chat.list.searchControl
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
}
