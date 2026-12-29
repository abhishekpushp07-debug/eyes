package studio.script.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
class StreamWordsTest {
    private val words = StreamWords()

    @Test
    fun onlyANumberBeforeTheTitlesWordIsACount() {
        assertEquals(1_204, words.countIn("Room 2 is open · 1,204 watching"))
        assertEquals(120_400, words.countIn("At 21.15, 1,20,400 Watching now"))
        assertEquals(12, words.countIn("12 watching"))
        assertNull(words.countIn("Room 2 is open"))
        assertNull(words.countIn("watching 12 doors"))
        assertNull(words.countIn("12 watchings"))
        assertNull(words.countIn("99999999999999999999 watching"), "a number nobody can show")
        assertEquals(7, StreamWords(viewers = "zuschauer").countIn("7 Zuschauer"))
        assertNull(StreamWords(viewers = "zuschauer").countIn("7 watching"))
    }

    @Test
    fun onlySymbolsAfterTheTitlesWordAreAReaction() {
        assertEquals("🎈🎈", words.symbolsIn("the chat: 🎈🎈"))
        assertEquals("❤️ 👍🏽", words.symbolsIn("The chat fills up · \"❤️ 👍🏽\" · nobody leaves"))
        assertNull(words.symbolsIn("🎈 before the chat"))
        assertNull(words.symbolsIn("they chatter 🎈"))
        assertNull(words.symbolsIn("the chat: \"open the gate\""))
    }
}
