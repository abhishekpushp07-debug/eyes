package studio.surfaces

import studio.surfaces.card.HintSheet
import studio.surfaces.card.RetryFeedback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class HintSheetTest {
    @Test
    fun onlyOneTapPerRevealedHintAndNoAutomaticDisclosure() {
        val sheet = HintSheet(TWO)
        val taps = mutableListOf<Unit>()
        sheet.revealed("early", ONE)
        assertNull(sheet.text)
        sheet.request { taps += Unit }
        sheet.request { error("duplicate") }
        sheet.revealed("First", ONE)
        assertEquals("First", sheet.text)
        sheet.request { taps += Unit }
        sheet.revealed("First", ONE)
        assertFalse(sheet.canRequest)
        sheet.revealed("Second", NONE)
        assertEquals("Second", sheet.text)
        assertEquals(TWO, taps.size)
        assertFalse(sheet.canRequest)
    }

    @Test
    fun linkRequiresTwoAttemptsAndAvailableHints() {
        val empty = HintSheet(NONE)
        empty.request { error("no hints") }
        assertFalse(RetryFeedback.forOption(true, TWO, empty.canRequest).hintVisible)
        assertFalse(RetryFeedback.forOption(true, ONE, true).hintVisible)
        assertTrue(RetryFeedback.forOption(false, TWO, true).hintVisible)
        assertTrue(RetryFeedback.forOption(true, ONE, true).strikeThrough)
        assertFalse(RetryFeedback.forOption(false, TWO, true).strikeThrough)
    }

    private companion object {
        const val TWO = 2
        const val ONE = 1
        const val NONE = 0
    }
}
