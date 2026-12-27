package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic message dimensions in dp.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MessagePlacementTest {
    private val effects = mutableListOf<String>()
    private val row = Modifier.size(310.dp, 57.dp)

    @Composable
    private fun message(
        label: String = "row",
        content: @Composable () -> Unit = { Box(row.messageBounds()) },
    ) {
        withMessageActions({ true }) {
            val action = rememberControlAction { effects.add(label) }
            val custom = CustomAccessibilityAction(label, action)
            Column(Modifier.semantics { customActions = listOf(custom) }) { content() }
        }
    }

    private fun ComposeView.node(label: String = "row") =
        chatNodes().single {
            it.config
                .getOrNull(SemanticsActions.CustomActions)
                ?.single()
                ?.label == label
        }

    private val SemanticsNode.action get() = config[SemanticsActions.CustomActions].single().action

    @Test
    fun unplacedParentRetiresActionsEvenWhenTheKeyStaysVisible() {
        var placed by mutableStateOf(false)
        withConversation(content = {
            Column {
                message("stable")
                Layout(content = { message() }) { children, constraints ->
                    val child = children.single().measure(constraints)
                    layout(child.width, child.height) { if (placed) child.place(0, 0) }
                }
            }
        }) { view ->
            val stable = view.node("stable").action
            val before = view.node().action
            assertFalse(before())
            placed = true
            view.settleChat(1)
            val initial = view.node()
            assertFalse(before())
            val saved = initial.action
            assertTrue(saved())

            placed = false
            view.settleChat(1)
            val retained = view.node()
            assertEquals(initial.id, retained.id)
            assertFalse(retained.boundsInRoot.isEmpty)
            val away = retained.action
            val hidden = listOf(saved(), away(), view.node().action())
            assertTrue(stable())

            placed = true
            view.settleChat(1)
            val current = view.node()
            assertEquals(initial.id, current.id)
            val restored = listOf(saved(), away(), current.action())
            assertTrue(stable())
            assertEquals(listOf(false, false, false), hidden)
            assertEquals(listOf(false, false, true), restored)
            assertEquals(listOf("row", "stable", "row", "stable"), effects)
        }
    }

    @Test
    fun detachingThePreviousSourceLeavesTheReplacementActive() {
        var original by mutableStateOf(true)
        var replacement by mutableStateOf(false)
        withConversation(content = {
            message {
                if (original) Box(row.messageBounds())
                if (replacement) Box(row.messageBounds())
            }
        }) { view ->
            val first = view.node().action
            assertTrue(first())
            replacement = true
            view.layoutChat()
            val second = view.node().action
            assertFalse(first())
            assertTrue(second())

            original = false
            view.layoutChat()
            assertFalse(first())
            assertTrue(second())
            assertTrue(view.node().action())
            replacement = false
            view.layoutChat()
            assertFalse(second())
            assertFalse(view.node().action())
            assertEquals(4, effects.size)
        }
    }
}
