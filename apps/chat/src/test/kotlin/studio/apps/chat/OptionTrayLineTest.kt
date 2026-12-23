package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.OptionTray
import studio.apps.chat.composer.PendingArea
import studio.apps.chat.composer.PendingKind
import studio.apps.chat.composer.ReplyGate
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.bottomArea
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.replyChips
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Zero-based option order, synthetic tap times and both sides of the 150 ms hold.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class OptionTrayLineTest {
    private val thread = ThreadId("current")
    private val gate = ReplyGate(thread, replyOpen = true, priorRevealed = true)
    private val silent = ReplyOption("Wait quietly", null)
    private val spoken = ReplyOption("Ask politely", "  May I?  ")
    private val submitted = mutableListOf<Int>()
    private val tray = OptionTray.create(thread, gate, { listOf(silent, spoken) }, submitted::add)

    @Test
    fun missingSpokenLineNeverSendsTheVisibleLabel() {
        assertTrue(tray.pick(0, 10))
        assertEquals(0, assertNotNull(tray.chosen).index)
        assertNull(tray.chosen?.ready)
        assertFalse(tray.open)
        assertFalse(tray.pick(1, 11))
        assertNull(tray.flight(160, 1))
        assertNull(tray.flight(900, 2))
        assertEquals(listOf(0), submitted)
    }

    @Test
    fun silentRetryNeedsConfirmedPlaybackAndSpokenRetryStillNeedsFlight() {
        assertTrue(tray.pick(0, 0))
        val tried = setOf(0)
        val pending = gate.copy(priorRevealed = false)
        assertNull(tray.retryAfterReply(thread, pending, tried, submitted::add))
        assertNull(tray.retryAfterReply(thread, gate, setOf(1), submitted::add))
        assertNull(tray.retryAfterReply(ThreadId("other"), gate, tried, submitted::add))
        val retry = assertNotNull(tray.retryAfterReply(thread, gate, tried, submitted::add))
        assertNull(tray.retryAfterReply(thread, gate, tried, submitted::add))
        assertFalse(retry.pick(0, 100))
        assertTrue(retry.pick(1, 101))
        assertEquals(spoken.spokenLine, retry.chosen?.ready?.text)
        assertNull(retry.retryAfterReply(thread, gate, setOf(1), submitted::add))
        assertNull(retry.flight(250, 1))
        val flight = assertNotNull(retry.flight(251, 1))
        assertEquals(spoken.spokenLine, flight.text)
        assertNull(retry.flight(252, 2))
        assertEquals(listOf(0, 1), submitted)
    }

    @Test
    fun silentActionCollapsesToIdleAndRetryExposesDisabledSemantics() {
        val current = mutableStateOf(tray)
        val area = PendingArea(thread, PendingKind.REPLY, revealed = true)
        val selector = mutableStateOf<ComposerState>(ComposerState.Idle)
        val words = Lexicons.defaults
        val style = sampleComposer(false)
        withConversation(content = {
            val active = current.value
            val request = BottomRequest(thread, interaction = area.takeIf { active.open })
            bottomArea(request, reduceMotion = true, timeline = {}) { kind ->
                if (kind == BottomKind.OPTIONS) {
                    replyChips(active.options, style, words) {
                        assertTrue(active.pick(it, 10))
                        selector.value = active.chosen?.ready ?: ComposerState.Idle
                    }
                } else {
                    composer(selector, words, style, ComposerActions({ error("Unexpected send") }, true))
                }
            }
        }) { view ->
            val chip = view.chatNodes().single { it.chatLabel() == silent.label }
            assertTrue(chip.config[SemanticsActions.OnClick].action?.invoke() == true)
            view.layoutChat()
            val labels = view.chatNodes().mapNotNull { it.chatLabel() }
            assertTrue(words.text(LexKeys.LIVE_PLACEHOLDER) in labels)
            assertFalse(labels.any { silent.label in it })
            current.value = assertNotNull(tray.retryAfterReply(thread, gate, setOf(0), submitted::add))
            view.layoutChat()
            val disabled = view.chatNodes().single { it.config.getOrNull(SemanticsProperties.Disabled) != null }
            assertEquals(listOf(silent.label, words.text(LexKeys.LIVE_DISABLED)).joinToString(), disabled.chatLabel())
            assertNull(disabled.config.getOrNull(SemanticsActions.OnClick))
            assertTrue(view.chatNodes().any { it.chatLabel() == spoken.label })
            assertEquals(listOf(0), submitted)
        }
    }
}
