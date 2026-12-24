package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.LocalArchivedConversation
import studio.apps.chat.composer.LocalConversationProof
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.timeline.QuoteGestures
import studio.engine.world.Item
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ProofActionsTest : ProofSessionFixture() {
    @Test
    fun bothLinesOfferTheSameActionOnlyInTheirActiveConversation() =
        exercise { time, owner ->
            val controller = assertNotNull(owner.open())
            val proof = ConversationProof(controller, owner.shown(controller.index)) { time.nowMs }
            val current = mutableStateOf<ConversationProof?>(proof)
            val archived = mutableStateOf(false)
            val original = time.director.state.value
            val rows = original.view.items(context).filterIsInstance<Item.Bubble>()
            val gestures = QuoteGestures({}, {}) { false }
            withConversation(content = {
                StudioTheme {
                    CompositionLocalProvider(
                        LocalConversationProof provides current.value,
                        LocalArchivedConversation provides archived.value,
                    ) {
                        Column {
                            for (row in rows) {
                                gestures.bubble(row, false) { BasicText((row.body as Body.Text).text) }
                            }
                        }
                    }
                }
            }) { view ->
                val actions = view.attachActions()
                assertEquals(rows.size, actions.size)
                assertTrue(actions.first().action())
                expectUnrelated(proof)
                archived.value = true
                view.layoutChat()
                assertTrue(view.attachActions().isEmpty())
                assertFalse(actions.last().action())
                archived.value = false
                current.value = null
                view.layoutChat()
                assertTrue(view.attachActions().isEmpty())
            }
            time.advanceUntilIdle()
            assertEquals(original.committedInputs, time.director.state.value.committedInputs)
        }

    private fun expectUnrelated(proof: ConversationProof) {
        var explained = false
        assertFalse(proof.choose(pin.value) { explained = true })
        assertTrue(explained)
    }

    private fun ComposeView.attachActions() =
        chatNodes()
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .filter { it.label == Lexicons.defaults.text(LexKeys.EVIDENCE_ATTACH) }
}
