package studio.apps.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.ledger.page.CommitPage
import studio.apps.ledger.page.FillState
import studio.apps.ledger.page.WordBank

internal class CommitPageTest {
    private val draft = FillState(WordBank(listOf("a"), "?"), COUNT)
    private val submissions = mutableListOf<List<String>>()
    private val page = CommitPage(draft) { submissions.add(it) }

    @Test
    fun theHoldAndSubmissionUseTheSameReadOnlySnapshot() {
        draft.write("a", FIRST)
        draft.write("?", SECOND)
        page.press(START)
        assertThrows(UnsupportedOperationException::class.java) { (draft.values as MutableList)[FIRST] = "?" }
        page.advance(HELD)
        assertThrows(UnsupportedOperationException::class.java) { (submissions.single() as MutableList).clear() }
        assertEquals(listOf("a", "?"), page.signed)
    }

    @Test
    fun incompleteDraftCannotPrepareAHoldAndSigningFreezesTheAnswers() {
        draft.write("a", FIRST)
        assertFalse(page.canSign)
        page.press(START)
        draft.write("?", SECOND)
        page.advance(HELD)
        assertTrue(submissions.isEmpty())
        page.press(START)
        page.advance(EARLY)
        assertTrue(submissions.isEmpty())
        page.advance(HELD)
        assertFalse(page.canSign)
        draft.clear(FIRST)
        draft.write("?", FIRST)
        page.press(HELD)
        page.advance(HELD + HELD)
        assertEquals(listOf("a", "?"), submissions.single())
        assertEquals(submissions.single(), page.signed)
    }

    @Test
    fun cancelledInterruptedAndEditedHoldsAreDiscarded() {
        draft.write("a", FIRST)
        draft.write("a", SECOND)
        page.press(START)
        page.cancel()
        page.advance(HELD)
        page.press(START)
        draft.clear(SECOND)
        draft.write("a", SECOND)
        page.advance(HELD)
        page.press(HELD)
        page.advance(START)
        page.advance(HELD + HELD)
        assertTrue(submissions.isEmpty())
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val COUNT = 2
        const val START = 0L
        const val EARLY = 599L
        const val HELD = 600L
    }
}
