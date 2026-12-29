package studio.script.model.story

import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Letters somebody counted by eye.
internal class WrittenLettersTest {
    @Test
    fun aLetterIsWhatAReaderSees() {
        val seen =
            mapOf(
                "" to 0,
                "gate" to 4,
                "e\u0301a" to 2,
                "पिता" to 2,
                "पति" to 2,
                "मीनू" to 2,
                "क्षमा" to 2,
                "स्त्री" to 1,
                "दफ़्तर" to 3,
                "क्\u200Dष" to 1,
                "\u200Dक" to 2,
                "भवन् है" to 5,
                "👩‍👩‍👧 a" to 3,
            )
        for ((text, count) in seen) {
            val letters = WrittenLetters.of(text)
            assertEquals(text, letters.joinToString(""))
            assertEquals(count, letters.size, "$letters")
        }
    }
}
