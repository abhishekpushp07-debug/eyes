package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.actionLine
import studio.apps.chat.live.boundAction
import studio.kernel.Lexicon
import studio.script.model.ir.ActionGlyph
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Three glyphs and a two-item forwarded card.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ActionLinesShotsTest {
    @Test
    fun onlyAnExplicitForwardBindingBecomesACountCard() {
        val words = Lexicon(mapOf("chat.action.forwarded" to "{count} forwarded"))
        val plain = "Forwarded"
        assertNull(actionLine(plain, null, 2, words).glyph)
        assertEquals(false, actionLine(plain, null, 2, words).compact)
        assertEquals(false, actionLine(plain, ActionGlyph.FORWARDED, 0, words).compact)
        val labels = listOf("Opened the document", "Called the studio", "Visited the gallery", plain)
        val kinds = listOf(ActionGlyph.OPENED, ActionGlyph.CALLED, ActionGlyph.VISITED, ActionGlyph.FORWARDED)
        val actions = kinds.mapIndexed { index, kind -> actionLine(labels[index], kind, 2, words) }
        assertEquals(kinds, actions.map { it.glyph })
        assertTrue(actions.last().compact)
        assertEquals("2 forwarded", actions.last().text)
        val passageFrame: @Composable () -> Unit = {
            Column {
                kinds.forEachIndexed { index, kind -> boundAction(labels[index], kind, 2, words) }
            }
        }
        withConversation(content = { StudioTheme { passageFrame() } }) { view ->
            val text = view.chatTexts()
            assertTrue(text.containsAll(labels.dropLast(1)))
            assertTrue("2 forwarded" in text)
        }
        cardShot("live-actionlines", content = passageFrame)
    }
}
