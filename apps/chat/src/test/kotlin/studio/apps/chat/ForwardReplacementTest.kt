package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ForwardCard
import studio.apps.chat.media.ForwardTarget
import studio.apps.chat.media.forwardCardView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Synthetic message range and count.
class ForwardReplacementTest {
    private val target = ForwardTarget("room", 12L)
    private val bundle = ForwardCard.Bundle("Room", 14, target)
    private val opened = mutableListOf<ForwardTarget>()

    @Test
    fun hidingTheSourceRetiresAnAccessibleJumpAndItsPreview() {
        val visible = mutableStateOf(true)
        withConversation(content = {
            forwardCardView(bundle, visible.value, {
                check(visible.value)
                sequenceOf("First\nSecond\nThird")
            }, { opened.add(it) })
        }) { view ->
            assertTrue("First\nSecond" in view.mediaLabels())
            val retained = view.jump()
            assertTrue(retained())
            visible.value = false
            view.layoutChat()
            assertFalse(view.mediaLabels().any { "First" in it })
            assertTrue(view.mediaNodes().none { it.config.getOrNull(SemanticsActions.OnClick) != null })
            assertFalse(retained())
            visible.value = true
            view.layoutChat()
            assertFalse(retained())
            assertTrue(view.jump()())
            assertEquals(listOf(target, target), opened)
        }
    }

    @Test
    fun anOldSourceJumpCannotOpenTheReplacementRange() {
        val latest = target.copy(firstSeq = null)
        val current = mutableStateOf(bundle)
        withConversation(content = {
            forwardCardView(current.value, true, { emptySequence() }, { opened.add(it) })
        }) { view ->
            val old = view.jump()
            current.value = bundle.copy(source = latest)
            view.layoutChat()
            assertFalse(old())
            assertTrue(view.jump()())
            assertEquals(listOf(latest), opened)
        }
    }

    private fun ComposeView.jump() =
        mediaNodes(true).firstNotNullOf {
            it.config.getOrNull(SemanticsActions.OnClick)?.action
        }
}
