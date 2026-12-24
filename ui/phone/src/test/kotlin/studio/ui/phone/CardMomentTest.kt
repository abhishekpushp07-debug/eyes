package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.ui.phone.cards.CardMoment
import studio.ui.phone.cards.CardMoments
import studio.ui.phone.cards.EarnedCard

internal class CardMomentTest {
    @Test
    fun onlyFirstRevealEmitsAndRestoreDoesNotReplay() {
        val first = EarnedCard("a", FIRST, "x")
        val second = EarnedCard("a", SECOND, "y")
        val moments = CardMoments(listOf(first))
        assertEquals(CardMoment.FLIP, moments.reveal(second, conversationOpen = true))
        assertNull(moments.reveal(second, conversationOpen = false))
        val shelf = moments.shelf("a")
        assertEquals(listOf(first, second), shelf)
        assertNull(CardMoments(shelf).reveal(second, conversationOpen = true))
    }

    @Test
    fun sparseSeriesStaySeparateAndOrdered() {
        val later = EarnedCard("a", LATER, "z")
        val first = EarnedCard("a", FIRST, "x")
        val moments = CardMoments(listOf(later))
        assertEquals(CardMoment.NOTICE, moments.reveal(first, conversationOpen = false))
        assertEquals(CardMoment.FLIP, moments.reveal(first.copy(series = "b"), conversationOpen = true))
        assertEquals(listOf(first, later), moments.shelf("a"))
        assertEquals(emptyList<EarnedCard<String>>(), moments.shelf("unknown"))
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val LATER = 7
    }
}
