package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ConversationCells
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.threadRow
import studio.apps.chat.media.mediaLines
import studio.apps.chat.timeline.quoteBlock
import studio.engine.query.ConversationRow
import studio.engine.query.Timeline
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class SessionMediaLinesTest {
    private val episode = MediaSessionFixture()
    private val plugin =
        ChatPlugin.fromManifest(
            episode.cast.threads
                .single()
                .host,
            ChatKind.CHAT,
            episode.cast.threads,
        )
    private val cells = ConversationCells(plugin, ChatStrings(episode.words).kinds)
    private val timeline = mutableStateOf<Timeline?>(null)
    private val current = mutableStateOf<SessionState?>(null)
    private var latest: ConversationRow? = null
    private val style = sampleStyle()

    @Test
    fun titleSessionUnlockAndRestartUseTheSameExactMediaInBothMountedSurfaces() {
        episode.playing().use { time ->
            val session = time.director
            time.scope.launch { cells.observe(session) }
            time.observe(session.state) { current.value = it }
            time.observe(session.selectors.timeline(episode.context)) { timeline.value = it }
            time.observe(session.selectors.conversationRows) { latest = it.singleOrNull() }
            time.advanceUntilIdle()
            withConversation(content = { content() }) { view ->
                val caption = "Foto — Blue sky"
                assertFalse(view.mediaLabels().any { caption in it })
                episode.unlock(time)
                view.layoutChat()
                val old = checkNotNull(timeline.value)
                val row = checkNotNull(cells.order.value.singleOrNull()).row.value
                assertEquals(caption, row.preview)
                assertEquals("photo", latest?.glyph)
                assertTrue(style.describe(row, caption) in view.mediaLabels(merged = true))
                assertTrue(caption in view.mediaLabels())
                session.intent(Intent.StartEpisode(episode.pack.header.episode))
                time.advanceUntilIdle()
                view.layoutChat()
                assertFalse(view.mediaLabels().any { caption in it })
                episode.unlock(time)
                view.layoutChat()
                val fresh = checkNotNull(timeline.value)
                assertEquals(old.items.single(), fresh.items.single())
                assertNotSame(old.items.single(), fresh.items.single())
                val after = checkNotNull(current.value)
                assertNull(after.mediaLines(episode.thread, old.items.single(), episode.cast, episode.words))
                assertTrue(caption in view.mediaLabels())
            }
        }
    }

    @Composable
    private fun content() {
        val state = current.value ?: return
        val rows = timeline.value ?: return
        val item = rows.items.singleOrNull() ?: return
        val lines = state.mediaLines(episode.thread, item, episode.cast, episode.words) ?: return
        Column {
            cells.order.value
                .singleOrNull()
                ?.let { threadRow(it.row.value, it.typing, style, RowActions({})) }
            val quote = lines.quote(episode.thread, item, Color.Blue)
            if (quote != null) quoteBlock(quote.model, TextStyle.Default, Color.White, {})
        }
    }
}
