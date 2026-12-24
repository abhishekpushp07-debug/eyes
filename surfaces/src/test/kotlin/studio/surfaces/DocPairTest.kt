package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.surfaces.compare.DetailRow
import studio.surfaces.compare.LinkedScroll
import studio.surfaces.compare.pairedDetails

class DocPairTest {
    @Test
    fun alignmentKeepsMissingDetailsEmptyAndScrollPositionsByLine() {
        val rows = pairedDetails(mapOf("a" to "first"), mapOf("b" to "other", "a" to "second"))
        assertEquals(listOf(DetailRow("a", "first", "second"), DetailRow("b", null, "other")), rows)
        val scroll = LinkedScroll(LINE, FRACTION)
        assertEquals(scroll.offset(HEIGHT) / HEIGHT, scroll.offset(OTHER) / OTHER)
    }

    private companion object {
        const val LINE = 7
        const val FRACTION = 0.25f
        const val HEIGHT = 12f
        const val OTHER = 20f
    }
}
