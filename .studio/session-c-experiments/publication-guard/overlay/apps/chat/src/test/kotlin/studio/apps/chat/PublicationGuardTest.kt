package studio.apps.chat

import studio.apps.chat.composer.publicationGuard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Virtual milliseconds and immutable, equal publications model taps on consecutive rendered snapshots.
@Suppress("MagicNumber")
class PublicationGuardTest {
    private data class Frame(
        val playback: Long,
    )

    @Test
    fun equalCopyAndReturnToTheOldFrameBothRetireTheDraw() {
        val original = Frame(1)
        var current = original
        val guard = publicationGuard { current }
        val old = guard.drawn()
        assertTrue(guard.press(old, 0) {})
        assertFalse(guard.enabled(guard.drawn(), 1))
        current = original.copy()
        assertFalse(guard.enabled(old, 1))
        val second = guard.drawn()
        assertTrue(guard.press(second, 2) {})
        current = original
        val replayed = guard.drawn()
        assertFalse(guard.enabled(old, 3))
        assertFalse(guard.enabled(second, 3))
        assertTrue(guard.enabled(replayed, 3))
        assertEquals(3L, replayed.version)
    }

    @Test
    fun aResizeRetiresTheTouchWithoutResettingTheCurrentSendLock() {
        val frame = Frame(1)
        val guard = publicationGuard { frame }
        val first = guard.drawn()
        assertTrue(guard.press(first, 0) {})
        guard.invalidateControls()
        val second = guard.drawn()
        assertFalse(guard.enabled(first, 399))
        assertFalse(guard.enabled(second, 399))
        assertTrue(guard.enabled(second, 400))
    }
}
