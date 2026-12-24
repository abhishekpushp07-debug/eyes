package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.surfaces.compare.DetailRow
import studio.surfaces.compare.pairedDetails

class DocPairTest {
    @Test
    fun alignmentKeepsMissingDetailsEmpty() {
        val rows = pairedDetails(mapOf("a" to "first"), mapOf("b" to "other", "a" to "second"))
        assertEquals(listOf(DetailRow("a", "first", "second"), DetailRow("b", null, "other")), rows)
    }
}
