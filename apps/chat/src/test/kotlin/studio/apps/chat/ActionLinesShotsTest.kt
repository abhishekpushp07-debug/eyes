package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.ActionKind
import studio.apps.chat.live.BoundAction
import studio.apps.chat.live.actionLine
import studio.apps.chat.live.playerAction
import studio.apps.chat.timeline.PillStyle
import studio.kernel.Lexicon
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
        assertNull(actionLine(plain, null, false, words))
        assertEquals(false, actionLine(plain, null, true, words)?.compact)
        val actions =
            listOf(
                BoundAction(ActionKind.OPENED, "→"),
                BoundAction(ActionKind.CALLED, "☎"),
                BoundAction(ActionKind.VISITED, "●"),
                BoundAction(ActionKind.FORWARDED, null, 2),
            ).map { checkNotNull(actionLine(plain, it, true, words)) }
        assertTrue(actions.last().compact)
        assertEquals("2 forwarded", actions.last().text)
        val glyphs = mutableListOf<String>()
        val style = PillStyle(Color.LightGray, TextStyle.Default)
        val passageFrame: @Composable () -> Unit = {
            Column {
                for (line in actions) {
                    playerAction(line, style) {
                        glyphs.add(it)
                        BasicText(it)
                    }
                }
            }
        }
        withConversation(content = passageFrame) { assertEquals(listOf("→", "☎", "●"), glyphs) }
        cardShot("live-actionlines", content = passageFrame)
    }
}
