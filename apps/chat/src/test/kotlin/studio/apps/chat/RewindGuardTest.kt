package studio.apps.chat

import studio.apps.chat.composer.IncomingAnnouncements
import studio.apps.chat.composer.InputGuard
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Revisit an earlier journal ordinal and a previous virtual time.
@Suppress("MagicNumber")
class RewindGuardTest {
    @Test
    fun revisitingAnOldVersionDoesNotReviveAnOldAction() {
        var version = 7L
        val guard = InputGuard { version }
        val held = guard.drawn()
        version++
        guard.drawn()
        version--
        val current = guard.drawn()
        assertFalse(guard.enabled(held, 1000))
        assertTrue(guard.enabled(current, 1000))
    }

    @Test
    fun rewindingClockDiscardsQueuedSpeech() {
        val output = mutableListOf<String>()
        val queue = IncomingAnnouncements(Lexicons.defaults, output::add)
        queue.add(1200, true, "Guest") { "Hidden" }
        queue.advance(1800, true)
        queue.advance(1300, true)
        queue.advance(3000, true)
        assertTrue(output.isEmpty())
    }

    @Test
    fun visibilityIsCheckedAgainBeforeAnnouncing() {
        val output = mutableListOf<String>()
        val queue = IncomingAnnouncements(Lexicons.defaults, output::add)
        var revealed = true
        queue.add(0, true, "Guest") { "Still here" }
        queue.add(1, true, "Guest") { "Hidden".takeIf { revealed } }
        queue.advance(999, true)
        revealed = false
        queue.advance(1000, true)
        val line = Lexicons.defaults.text(LexKeys.LIVE_ANNOUNCE, "sender" to "Guest", "body" to "Still here")
        assertEquals(listOf(line), output)
        queue.add(1100, true, "Guest") { "Never shown".takeIf { revealed } }
        revealed = true
        queue.advance(2200, true)
        assertEquals(1, output.size)
    }
}
