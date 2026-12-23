package studio.apps.chat

import studio.apps.chat.media.Transcript
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TranscriptTest {
    @Test
    fun onlyOuterMatchingQuotationMarksAreRemoved() {
        val note = Transcript("“One\n‘two’\nTHRÉE”")
        assertEquals("One\n‘two’\nTHRÉE", note.text)
        assertEquals(listOf("one", "two", "three"), note.searchTokens)
        assertEquals("A \"quoted\" word", Transcript("\"A \"quoted\" word\"").text)
        assertEquals("“open", Transcript("“open").text)
        assertEquals("“mixed\"", Transcript("“mixed\"").text)
        assertEquals(" untrimmed ", Transcript("« untrimmed »").text)
    }

    @Test
    fun emptyDisablesToggleAndAvailableSearchOrFailureExpands() {
        val missing = Transcript("“  ”")
        assertNull(missing.text)
        assertFalse(missing.initiallyExpanded(true, true, true))
        assertFalse(Transcript(null).available)
        val note = Transcript("sample")
        assertTrue(note.initiallyExpanded(true, false, false))
        assertTrue(note.initiallyExpanded(false, true, false))
        assertTrue(note.initiallyExpanded(false, false, true))
        assertFalse(note.initiallyExpanded(false, false, false))
    }
}
