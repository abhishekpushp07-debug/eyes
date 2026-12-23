package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.ConversationSelection
import studio.apps.chat.timeline.SelectionAction
import studio.apps.chat.timeline.selectionActions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Narrow split screen and enlarged type stress all three touch and speech targets.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class SelectionTargetTest {
    @Test
    fun allActionsHaveDistinctFortyEightDpTargetsAndSpeakTheirLabel() {
        val active = ConversationSelection {}
        active.state.longPress(8)
        val labels = listOf("Save as evidence", "Use as answer", "Info")
        val taps = mutableListOf<Pair<Long, SelectionAction>>()
        val style = sampleStyle().palette.detail
        withConversation(ChatViewport(width = 280, scale = 1.5f), content = {
            Box {
                selectionActions(active, true, style, { labels[it.ordinal] }) { key, action ->
                    taps.add(key to action)
                }
            }
        }) { view ->
            val controls = view.chatNodes().filter { it.config.getOrNull(SemanticsProperties.Role) == Role.Button }
            assertEquals(3, controls.size)
            assertTrue(controls.all { it.size.width >= 48 && it.size.height >= 48 })
            assertTrue(controls.zipWithNext().all { (a, b) -> a.boundsInRoot.right <= b.boundsInRoot.left })
            assertEquals(labels, controls.map { it.config[SemanticsProperties.Text].single().text })
            for (button in controls) assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertEquals(SelectionAction.entries.map { 8L to it }, taps)
        }
    }
}
