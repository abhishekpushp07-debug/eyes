package studio.ui.phone

import studio.ui.phone.notify.PreviewSource
import studio.ui.phone.notify.PreviewSurface
import studio.ui.phone.notify.Previews
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class PreviewsTest {
    @Test
    fun groupPrefixMediaAndBreaks() {
        val row = PreviewSource("one\r\ntwo\u2028three", groupSender = "First Last")
        assertEquals("First: one two three", Previews.text(row, PreviewSurface.SHADE))
        assertEquals("First: Photo", Previews.text(row.copy(mediaPhrase = "Photo"), PreviewSurface.BANNER))
    }

    @Test
    fun retainedDeletionIsStrictlyLockOnly() {
        val row = PreviewSource("Prior", deletedPhrase = "Deleted", lockKeeps = true)
        assertEquals("Prior", Previews.text(row, PreviewSurface.LOCK))
        for (surface in listOf(PreviewSurface.THREAD, PreviewSurface.SHADE, PreviewSurface.BANNER)) {
            assertEquals("Deleted", Previews.text(row, surface))
        }
        assertEquals("Deleted", Previews.text(row.copy(lockKeeps = false), PreviewSurface.LOCK))
    }

    @Test
    fun totalTwoLineCapacityTruncatesOnlyAtWholeClusters() {
        val text = "A👨‍👩‍👧‍👦BC"
        assertEquals(2, Previews.MAX_LINES)
        assertEquals("A👨‍👩‍👧‍👦…", Previews.fit(text, 3))
        assertEquals(text, Previews.fit(text, 4))
        assertEquals("", Previews.fit(text, 0))
        assertEquals("…", Previews.fit(text, 1))
    }
}
