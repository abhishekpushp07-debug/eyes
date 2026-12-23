package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.field
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Thirty independent arrival frames and two-grapheme test text.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ComposerTest {
    @Test
    fun arrivalsDoNotInvalidateTheIsolatedSelector() {
        val parent = mutableIntStateOf(0)
        val state = mutableStateOf<ComposerState>(ComposerState.Idle)
        val style = sampleComposer(false)
        var composed = 0
        var observed = 0
        val actions = ComposerActions({}, true, onComposed = { composed++ })
        withConversation(content = {
            val event = parent.intValue
            SideEffect { observed = event }
            Box { composer(state, sampleWords, style, actions) }
        }) { view ->
            repeat(30) {
                parent.intValue++
                view.settleChat(1)
            }
            assertEquals(30, observed)
            assertEquals(1, composed)
            state.value = ComposerState.Ready("Ready")
            view.settleChat()
            assertTrue(composed > 1)
        }
    }

    @Test
    fun composingNeverCutsAJoinedCharacterOrChangesTheSpokenBody() {
        val first = ComposerState.Composing("👩🏽‍💻x", 1)
        assertEquals("👩🏽‍💻", first.field(sampleWords).visible)
        assertEquals(first.field(sampleWords).spoken, first.copy(typed = 2).field(sampleWords).spoken)
        assertEquals("", first.copy(typed = -1).field(sampleWords).visible)
    }
}
