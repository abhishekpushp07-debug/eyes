package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.OptionTray
import studio.apps.chat.composer.ReplyGate
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.replyChips
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Supplied disabled indices are separate from the text. Times are on the director's active clock.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class OptionRetryTest {
    private val thread = ThreadId("current")
    private val gate = ReplyGate(thread, replyOpen = true, priorRevealed = true)
    private val choices =
        listOf(ReplyOption("One", "First"), ReplyOption("Two", "Second"), ReplyOption("Three", "Third"))
    private val posted = mutableListOf<Int>()
    private val initial = OptionTray.create(thread, gate, { choices }, posted::add)

    @Test
    fun onlyAConfirmedRetryAfterFlightCanReplaceTheOldTray() {
        val disabled = setOf(1)
        assertTrue(initial.pick(1, 0))
        assertNull(initial.retryAfterReply(thread, gate, disabled, posted::add))
        assertEquals("Second", initial.flight(150, 8)?.text)
        assertNull(initial.retryAfterReply(thread, gate, emptySet(), posted::add))
        assertNull(initial.retryAfterReply(thread, gate.copy(priorRevealed = false), disabled, posted::add))
        assertNull(initial.retryAfterReply(thread, gate.copy(replyOpen = false), disabled, posted::add))
        val other = ThreadId("other")
        assertNull(initial.retryAfterReply(other, gate.copy(thread = other), disabled, posted::add))
        val next = checkNotNull(initial.retryAfterReply(thread, gate, disabled, posted::add))
        assertNull(initial.retryAfterReply(thread, gate, disabled, posted::add))
        assertFalse(initial.pick(0, 900))
        assertFalse(next.pick(1, 901))
        assertTrue(next.pick(2, 902))
        assertEquals("Third", next.flight(1052, 9)?.text)
        val last = checkNotNull(next.retryAfterReply(thread, gate, setOf(2), posted::add))
        assertEquals(choices.map { it.label }, last.options.map { it.label })
        assertEquals(listOf(true, false, false), last.options.map { it.enabled })
        assertTrue(last.pick(0, 1200))
        assertEquals(listOf(1, 2, 0), posted)
    }

    @Test
    fun pickingCollapsesTheActualTrayBeforeASelectorUpdate() {
        val state = mutableStateOf(initial)
        val style = sampleComposer(false)
        withConversation(content = {
            Box {
                val tray = state.value
                if (tray.open) replyChips(tray.options, style, "Replies", "Used") { tray.pick(it, 0) }
            }
        }) { view ->
            val second = view.chatNodes().single { it.chatLabel() == "Two" }
            assertTrue(second.config[SemanticsActions.OnClick].action?.invoke() == true)
            view.layoutChat()
            assertTrue(view.chatNodes().none { it.chatLabel() == "Replies" })
            assertEquals("Second", initial.chosen?.ready?.text)
            assertEquals("Second", initial.flight(150, 8)?.text)
            state.value = checkNotNull(initial.retryAfterReply(thread, gate, setOf(1), posted::add))
            view.layoutChat()
            val used = view.chatNodes().single { it.chatLabel() == "Two, Used" }
            assertTrue(used.config.getOrNull(SemanticsProperties.Disabled) != null)
            assertEquals(listOf(1), posted)
        }
    }
}
