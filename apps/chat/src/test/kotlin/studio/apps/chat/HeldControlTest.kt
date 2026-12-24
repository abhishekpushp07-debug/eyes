package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.replyAction
import studio.apps.chat.composer.replyChips
import studio.apps.chat.timeline.ConversationSelection
import studio.apps.chat.timeline.selectionActions
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Hold the same accessibility action across a real node update at enlarged text size.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class HeldControlTest {
    private val viewport = ChatViewport(scale = 1.3f)
    private val style = sampleComposer(false)

    private fun ComposeView.tapFor(label: String): () -> Boolean {
        val node = chatNodes().single { it.chatLabel() == label }
        return checkNotNull(node.config[SemanticsActions.OnClick].action)
    }

    @Test
    fun idleAndGhostShowAButtonWithoutATap() {
        val state = mutableStateOf<ComposerState>(ComposerState.Idle)
        val actions = ComposerActions({ error("Inert action") }, true)
        withConversation(viewport, content = { composer(state, sampleWords, style, actions) }) { view ->
            for (next in listOf(ComposerState.Idle, ComposerState.Ghost("Changed", null))) {
                state.value = next
                view.layoutChat()
                val node = view.chatNodes().single { it.chatLabel() == sampleWords.send }
                assertTrue(node.config.getOrNull(SemanticsProperties.Disabled) != null)
                assertNull(node.config.getOrNull(SemanticsActions.OnClick))
            }
        }
    }

    @Test
    fun earlierSendCannotSendAReplacementLine() {
        val state = mutableStateOf<ComposerState>(ComposerState.Ready("Earlier"))
        val sent = mutableListOf<ComposerState>()
        val actions = ComposerActions({ sent.add(state.value) }, true)
        withConversation(viewport, content = { composer(state, sampleWords, style, actions) }) { view ->
            val earlier = view.tapFor(sampleWords.send)
            state.value = ComposerState.Ready("Later")
            view.layoutChat()
            assertFalse(earlier())
            assertTrue(sent.isEmpty())
            assertTrue(view.tapFor(sampleWords.send)())
            assertEquals(listOf(state.value), sent)
        }
    }

    @Test
    fun disabledRetryCannotUseItsFormerAction() {
        val option = ReplyOption("First option", "First")
        val rest = ReplyOption("Second option", "Second")
        val choices = mutableStateOf(listOf(option, rest))
        val picked = mutableListOf<Int>()
        withConversation(viewport, content = {
            replyChips(choices.value.toPersistentList(), style, Lexicons.defaults, picked::add)
        }) { view ->
            val earlier = view.tapFor(option.label)
            choices.value = listOf(option.copy(enabled = false), rest)
            view.layoutChat()
            val disabled = view.chatNodes().single { it.config.getOrNull(SemanticsProperties.Disabled) != null }
            assertNull(disabled.config.getOrNull(SemanticsActions.OnClick))
            assertTrue(disabled.size.height >= 48)
            assertFalse(earlier())
            assertTrue(picked.isEmpty())
            assertTrue(view.tapFor(rest.label)())
            assertEquals(listOf(1), picked)
        }
    }

    @Test
    fun previousSelectionActionCannotTargetTheNewRow() {
        val selection = ConversationSelection({})
        val submitted = mutableListOf<Long>()
        selection.state.longPress(7)
        withConversation(viewport, content = {
            selectionActions(selection, false, TextStyle.Default, { it.name }) { row, _ -> submitted.add(row) }
        }) { view ->
            fun save(): () -> Boolean {
                val first = view.chatNodes().first { it.config.getOrNull(SemanticsActions.OnClick) != null }
                return checkNotNull(first.config[SemanticsActions.OnClick].action)
            }
            val prior = save()
            selection.state.longPress(8)
            view.layoutChat()
            assertFalse(prior())
            assertTrue(submitted.isEmpty())
            assertTrue(save()())
            assertEquals(listOf(8L), submitted)
        }
    }

    @Test
    fun replyToHiddenMessageExpiresWithTheRow() {
        val visible = mutableStateOf(true)
        var replies = 0
        withConversation(viewport, content = {
            if (visible.value) Box(Modifier.size(48.dp).replyAction("Reply") { replies++ })
        }) { view ->
            val node = view.chatNodes().single { it.config.getOrNull(SemanticsActions.CustomActions) != null }
            val reply = node.config[SemanticsActions.CustomActions].single()
            visible.value = false
            view.layoutChat()
            assertFalse(reply.action())
            assertEquals(0, replies)
        }
    }
}
