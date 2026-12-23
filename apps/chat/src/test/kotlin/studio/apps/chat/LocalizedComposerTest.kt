package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.composer
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// A two-character preview must expose the complete line in the spoken phrase.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class LocalizedComposerTest {
    private val spanish =
        Lexicons.layered(
            mapOf(
                LexKeys.LIVE_PLACEHOLDER to "Mensaje nuevo",
                LexKeys.LIVE_FINISH to "Completar",
                LexKeys.LIVE_SEND to "Enviar",
                LexKeys.LIVE_MESSAGE to "{body} — tu mensaje",
            ),
        )

    @Test
    fun changesVisiblePlaceholderAndSpokenGrammarOnAMountedComposer() {
        assertTrue(spanish.warnings.isEmpty())
        val words = mutableStateOf(Lexicons.defaults)
        val state = mutableStateOf<ComposerState>(ComposerState.Idle)
        val actions = ComposerActions({}, true)
        val style = sampleComposer(false)
        withConversation(content = {
            Box { composer(state, words.value, style, actions) }
        }) { view ->
            view.assertLabels("Message", "Send")
            val original = view.captureChat()
            words.value = spanish.value
            view.layoutChat()
            view.assertLabels("Mensaje nuevo", "Enviar")
            assertFalse(original.sameAs(view.captureChat()))
            state.value = ComposerState.Composing("Buenos días", 2)
            view.layoutChat()
            view.assertLabels("Buenos días — tu mensaje", "Completar")
            state.value = ComposerState.Ready("Buenos días")
            view.layoutChat()
            view.assertLabels("Buenos días — tu mensaje", "Enviar")
            words.value = Lexicons.defaults
            state.value = ComposerState.Composing("Hello", 2)
            view.layoutChat()
            view.assertLabels("Your message, Hello", "Complete")
        }
    }

    private fun ComposeView.assertLabels(
        body: String,
        action: String,
    ) {
        val labels = chatNodes().mapNotNull { it.chatLabel() }
        assertTrue(body in labels)
        assertTrue(action in labels)
    }
}
