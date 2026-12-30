package studio.script.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class SpeechProfileTest {
    private val speech = SpeechProfile()

    @Test
    fun aLineLastsAsLongAsItIsSpoken() {
        assertEquals(TWELVE_SECONDS, speech.durationMs(List(THIRTY) { "word" }.joinToString(" ") + "."))
        assertEquals(SIX_SECONDS, SpeechProfile(TWICE_AS_FAST).durationMs("word ".repeat(THIRTY)))
    }

    /** Whoever writes three dots wants them to be noticed. */
    @Test
    fun aLineWithoutAWordIsASilence() {
        assertEquals(SILENCE, speech.durationMs(" … — "))
        assertEquals(NOTHING, speech.durationMs(" "))
    }

    @Test
    fun aBreathIsTakenBetweenSentencesOnly() {
        assertEquals(TWO_WORDS + BREATH, speech.durationMs("Yes. Speak."))
        assertEquals(TWO_WORDS + BREATH, speech.durationMs("“Yes?” Speak"))
        assertEquals(TWO_WORDS + BREATH, speech.durationMs("हाँ। बोलो"))
        assertEquals(TWO_WORDS, speech.durationMs("at 21.15"))
    }

    @Test
    fun aVoiceThatNeverMovesIsRefused() {
        assertFailsWith<IllegalArgumentException> { SpeechProfile(STANDING) }
        assertFailsWith<IllegalArgumentException> { SpeechProfile(stopPauseMs = BACKWARDS) }
    }

    private companion object {
        const val THIRTY = 30
        const val TWELVE_SECONDS = 12_000L
        const val SIX_SECONDS = 6_000L
        const val TWICE_AS_FAST = 300
        const val STANDING = 0
        const val BACKWARDS = -1
        const val TWO_WORDS = 800L
        const val BREATH = 250L
        const val SILENCE = 1_000L
        const val NOTHING = 0L
    }
}
