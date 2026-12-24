package studio.surfaces

import studio.surfaces.card.DecisionPrompt
import studio.surfaces.card.DecisionRow
import studio.surfaces.card.DecisionSheet
import studio.surfaces.card.RetryFeedback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class RetryFeedbackTest {
    @Test
    fun offerWrittenHintsOnlyAfterTheSecondAttempt() {
        assertEquals(RetryFeedback(true, false), RetryFeedback.forOption(true, FIRST, true))
        assertEquals(RetryFeedback(false, true), RetryFeedback.forOption(false, SECOND, true))
        assertFalse(RetryFeedback.forOption(true, SECOND, false).hintVisible)
    }

    @Test
    fun triedRowsStayDisabledAndTheLastAnswerNeedsATap() {
        val rows = listOf("a", "b", "c").map { DecisionRow(it, it) }
        val sheet = DecisionSheet(DecisionPrompt(null, "Pick one"), rows)
        val sent = mutableListOf<String>()
        for (id in listOf("a", "b")) {
            assertTrue(sheet.choose(id, sent::add))
            assertTrue(sheet.retry(sent.toSet()))
        }
        assertEquals(listOf("a", "b"), sent)
        assertEquals(listOf("c"), sheet.rows.filter { it.enabled }.map { it.id })
        assertTrue(sheet.visible)
        assertTrue(sheet.choose("c", sent::add))
        assertEquals(listOf("a", "b", "c"), sent)
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
    }
}
