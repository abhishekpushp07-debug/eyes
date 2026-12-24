package studio.apps.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.apps.ledger.page.PageChoice

internal class PageChoiceTest {
    @Test
    fun aConsumerCannotRestoreAStruckChoice() {
        val taps = mutableListOf<String>()
        val card = PageChoice("?", listOf("a", "b"), setOf("a"), null) { taps.add(it) }
        assertThrows(UnsupportedOperationException::class.java) {
            (card.rows as MutableList).add(PageChoice.Row("a", false))
        }
        card.activate("a")
        assertEquals(emptyList<String>(), taps)
    }

    @Test
    fun tapsAreOneShotUntilTheDecisionOwnerSuppliesANewSnapshot() {
        val taps = mutableListOf<String>()
        val options = listOf("a", "b")
        val first = PageChoice("?", options, emptySet(), null) { taps.add(it) }
        first.activate("a")
        first.activate("a")
        first.activate("b")
        assertEquals(listOf("a"), taps)
        val retry = PageChoice("?", options, setOf("a"), null) { taps.add(it) }
        retry.activate("b")
        assertEquals(options, taps)
    }

    @Test
    fun retryKeepsOptionsInPlaceAndForwardsOnlySelectableTaps() {
        val taps = mutableListOf<String>()
        val card = PageChoice("?", listOf("a", "b"), setOf("a"), "…") { taps.add(it) }
        assertEquals(listOf("a", "b"), card.rows.map { it.option })
        assertEquals(listOf(true, false), card.rows.map { it.struckThrough })
        card.activate("a")
        card.activate("c")
        card.activate("b")
        assertEquals(listOf("b"), taps)
        assertEquals("…", card.narration)
    }
}
