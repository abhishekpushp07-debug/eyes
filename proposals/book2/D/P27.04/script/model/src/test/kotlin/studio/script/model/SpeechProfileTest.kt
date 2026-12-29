package studio.script.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class SpeechProfileTest {
    @Test fun thirtyWordsAndTwoStops() {
        val phrase = List(15) { "word" }.joinToString(" ")
        val profile = SpeechProfile()
        assertEquals(12_000L, profile.durationMs("$phrase $phrase"))
        assertEquals(12_500L, profile.durationMs("$phrase. $phrase."))
    }

    @Test fun rejectOutOfRangeValuesBeforeUse() {
        for (wpm in listOf(109, 191, 300)) {
            val error = assertFailsWith<IllegalArgumentException> { SpeechProfile(wordsPerMinute = wpm) }
            assertEquals("SEMANTIC_SPEECH_RANGE", error.message)
        }
        for (pause in listOf(199, 1501)) {
            val error = assertFailsWith<IllegalArgumentException> { SpeechProfile(answerPauseMs = pause) }
            assertEquals("SEMANTIC_SPEECH_RANGE", error.message)
        }
        assertFailsWith<IllegalArgumentException> { SpeechProfile(stopPauseMs = -1) }
    }

    @Test fun titleDefaultAndContactOverrideAtInclusiveBounds() {
        val title = PacingProfile(SpeechProfile(110, 200, 0))
        val contact = SpeechProfile(190, 1500)
        assertSame(contact, title.speechFor(contact))
        assertSame(title.speech, title.speechFor(null))
        assertEquals(60_000L, contact.durationMs("word ".repeat(190)))
        assertEquals(545L, title.speech.durationMs("word."))
    }

    @Test fun blankTextDecimalsAndAdjacentStops() {
        val speech = SpeechProfile(stopPauseMs = 100)
        assertEquals(0L, speech.durationMs(" \t... \n"))
        assertEquals(1_300L, speech.durationMs("  One\t2.5\u00a0“three...”\n"))
        assertEquals(4_294_968_094L, SpeechProfile(stopPauseMs = Int.MAX_VALUE).durationMs("One. Two."))
    }
}
