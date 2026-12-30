package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.IncomingAnnouncements
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.replyAction
import studio.apps.chat.composer.replyChips
import studio.kernel.Lexicon
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Raw semantics and target sizes are inspected at mdpi.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ComposerA11yTest {
    @Test
    fun fullMessageAndOptionsAreReadableAndSwipeHasAnAction() {
        val style = sampleComposer(false)
        val text = "Complete text"
        val selector = mutableStateOf<ComposerState>(ComposerState.Composing(text, 1))
        val options = listOf(ReplyOption("First", "A"), ReplyOption("Second", "B", false))
        var replies = 0
        withConversation(content = {
            Column {
                composer(selector, sampleWords, style, ComposerActions({}, true))
                replyChips(options.toPersistentList(), style, "Choose a reply, 2 options", "Already said") {}
                Box(Modifier.size(48.dp).replyAction("Reply to this message") { replies++ })
            }
        }) { view ->
            assertTrue(sampleWords.message(text) in view.chatNodes().mapNotNull { it.chatLabel() })
            selector.value = ComposerState.Ready(text)
            view.layoutChat()
            val nodes = view.chatNodes()
            val controls = nodes.filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
            assertEquals(3, controls.size)
            assertTrue(controls.all { it.size.width >= 48 && it.size.height >= 48 })
            assertEquals(listOf("Send", "First", "Second, Already said"), controls.map { it.chatLabel() })
            val collection = nodes.single { it.config.getOrNull(SemanticsProperties.CollectionInfo) != null }
            assertEquals(2, collection.config[SemanticsProperties.CollectionInfo].rowCount)
            assertTrue(controls.last().config.getOrNull(SemanticsProperties.Disabled) != null)
            val custom = nodes.mapNotNull { it.config.getOrNull(SemanticsActions.CustomActions) }.flatten().single()
            assertEquals("Reply to this message", custom.label)
            assertTrue(custom.action())
            assertEquals(1, replies)
        }
    }

    @Test
    fun threeIncomingMessagesShareOnePoliteAnnouncement() {
        val output = mutableListOf<String>()
        val words = Lexicon(mapOf("chat.a11y.incoming" to "{sender}: {body}"))
        val speaker = IncomingAnnouncements(words, output::add)
        for (time in listOf(1L, 300L, 999L)) speaker.add(time, true, "Guest") { time.toString() }
        speaker.advance(1000, true)
        assertTrue(output.isEmpty())
        speaker.advance(1001, true)
        assertEquals(listOf("Guest: 1\nGuest: 300\nGuest: 999"), output)
        speaker.add(1100, true, "Guest") { "Queued" }
        speaker.advance(1200, false)
        speaker.advance(2500, true)
        assertEquals(1, output.size)
    }
}
