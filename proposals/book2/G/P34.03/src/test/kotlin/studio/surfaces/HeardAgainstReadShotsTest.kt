package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.compare.HeardAgainstRead
import studio.surfaces.compare.HeardAgainstRead.Line
import studio.surfaces.compare.HeardAgainstRead.Panel.*

/** Synthetic state for side-by-side and tabbed layouts. Device captures remain open. */
internal class HeardAgainstReadShotsTest {
    @Test fun bothLayoutsKeepOneControlAndIndependentScrollPositions() {
        val view = HeardAgainstRead(listOf(Line("L", "p1")), listOf("A ", "B."))
        assertTrue(view.showDocument && view.showTranscript && view.playVisible)
        assertTrue(view.scroll(DOCUMENT, 96))
        assertTrue(view.scroll(TRANSCRIPT, 25))
        assertTrue(view.choose(0))
        val shown = requireNotNull(view.answer)
        view.narrow = true
        assertTrue(view.showDocument && !view.showTranscript && view.playVisible)
        assertTrue(view.tab(TRANSCRIPT))
        assertTrue(!view.showDocument && view.showTranscript && view.playVisible)
        assertTrue(view.playPause { it })
        assertFalse(view.choose(0))
        assertFalse(view.submit(shown) { error("hidden") })
        assertFalse(view.scroll(DOCUMENT, 0))
        assertTrue(view.scroll(TRANSCRIPT, 50))
        assertTrue(view.tab(DOCUMENT))
        assertTrue(view.playVisible)
        assertEquals(96, view.documentOffset)
        assertEquals(50, view.transcriptOffset)
        assertSame(shown, view.answer)
        view.narrow = false
        assertTrue(view.showDocument && view.showTranscript && view.playVisible)
    }
}
