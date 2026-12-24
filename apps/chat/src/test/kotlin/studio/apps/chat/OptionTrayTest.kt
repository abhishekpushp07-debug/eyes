package studio.apps.chat

import studio.apps.chat.composer.OptionTray
import studio.apps.chat.composer.ReplyGate
import studio.apps.chat.composer.ReplyOption
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Zero-based script order and the 150 ms ready hold.
@Suppress("MagicNumber")
class OptionTrayTest {
    private val thread = ThreadId("thread")
    private val gate = ReplyGate(thread, replyOpen = true, priorRevealed = true)

    @Test
    fun pendingPickDisablesEveryLabelAndARejectionRestoresOnlyAvailableOptions() {
        val labels = listOf(ReplyOption("First", null), ReplyOption("Second", null, enabled = false))
        var reject: (() -> Unit)? = null
        val tray =
            OptionTray.deferred(thread, labels) { _, time, reply ->
                reject = { reply(null, time) }
                true
            }
        assertTrue(tray.pick(0, 0))
        assertTrue(tray.options.none { it.enabled })
        assertFalse(tray.pick(0, 0))
        checkNotNull(reject).invoke()
        assertEquals(labels, tray.options)
    }

    @Test
    fun callerMutationCannotChangeDrawnOptionsOrConfirmedWords() {
        val source = mutableListOf(ReplyOption("Hello", "First"))
        val tray = OptionTray.create(thread, gate, { source }) {}
        source.clear()
        assertEquals("Hello", tray.options.single().label)
        assertTrue(tray.pick(0, 0))
        assertEquals("First", tray.chosen?.ready?.text)
    }

    @Test
    fun sendOnlyTheQuotedWordsAndNeverPostASecondChoice() {
        val calls = mutableListOf<Int>()
        val options = listOf(ReplyOption("First", "First", false), ReplyOption("Say hello", "hello"))
        val tray = OptionTray.create(thread, gate, { options }, calls::add)
        assertFalse(tray.pick(0, 0))
        assertFalse(tray.pick(2, 0))
        assertTrue(tray.pick(1, 40))
        assertFalse(tray.pick(1, 41))
        assertFalse(tray.open)
        assertEquals(listOf(1), calls)
        assertEquals("hello", tray.chosen?.ready?.text)
        assertNull(tray.flight(189, 1))
        assertEquals("hello", tray.flight(190, 1)?.text)
        assertNull(tray.flight(191, 1))
    }

    @Test
    fun unrevealedOrOtherThreadChoicesAreNeverRead() {
        for (closed in listOf(
            gate.copy(priorRevealed = false),
            gate.copy(replyOpen = false),
            gate.copy(thread = ThreadId("elsewhere")),
        )) {
            val tray = OptionTray.create(thread, closed, { error("hidden options") }, { error("no choice") })
            assertFalse(tray.open)
        }
    }
}
