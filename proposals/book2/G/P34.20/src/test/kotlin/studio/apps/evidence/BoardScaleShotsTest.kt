package studio.apps.evidence

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.board.BoardScale
import studio.apps.evidence.board.BoardScale.Kind

/** Grouped and filtered JVM states only. Android captures remain open. */
internal class BoardScaleShotsTest {
    @Test fun groupedGridAndPickerShareNewestFirstFilteredCards() {
        val board = BoardScale(sixtyPins())
        assertEquals(listOf(60, 59), board.view().days.first().cards.take(2).map { it.key })
        val filtered = board.view(setOf(Kind.PAPER), "caf")
        assertEquals(listOf(6, 5, 3, 2), filtered.days.map { it.heading })
        assertEquals(listOf(60, 45, 30, 15), filtered.picker.map { it.key })
    }
}
