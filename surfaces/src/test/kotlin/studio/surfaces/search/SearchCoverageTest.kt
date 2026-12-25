package studio.surfaces.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.Studio
import studio.ui.phone.shell.LocalSearchCoverage
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class SearchCoverageTest : ConversationFixture() {
    @Test
    fun onlyExpandedThreadSearchCoversTheVisit() {
        val title = title()
        playing(title).use { run ->
            val session = run.director
            val feedback = SearchFeedback(session)
            val jump: (ThreadId, Int) -> Unit = { _, _ -> error("Unexpected jump") }
            val search = SearchEntry(session, title, EmptyCoroutineContext, jump, feedback)
            val changes = mutableListOf<Boolean>()
            val cover: @Composable () -> Unit = {
                DisposableEffect(Unit) {
                    changes.add(true)
                    onDispose { changes.add(false) }
                }
            }
            var minimize = ""
            var restore = ""
            spokenScreen({
                minimize = Studio.lexicon.text(LexKeys.SEARCH_MINIMIZE)
                restore = Studio.lexicon.text(LexKeys.SEARCH_RESTORE)
                CompositionLocalProvider(LocalSearchCoverage provides cover) {
                    search.Show(chat.id) { error("Search must stay mounted") }
                }
            }) {
                nodes()
                pick(minimize)
                assertTrue(nodes().any { it.label == restore })
                assertEquals(listOf(true, false), changes)
                pick(restore)
                assertTrue(nodes().any { it.label == minimize })
                assertEquals(listOf(true, false, true), changes)
            }
            assertEquals(listOf(true, false, true, false), changes)
        }
    }
}
