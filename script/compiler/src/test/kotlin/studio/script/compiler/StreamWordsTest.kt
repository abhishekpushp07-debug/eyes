package studio.script.compiler

import studio.script.compiler.check.StreamWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
internal class StreamWordsTest {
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
        val german = StreamWords(viewers = listOf("zuschauer"))
        assertEquals(7, german.countIn("7 Zuschauer"))
        assertNull(german.countIn("7 watching"))
    }

    @Test
    fun aTimeOfDayIsNoCountAndTheLastCountStands() {
        assertNull(words.countIn("Somebody stood there at 21.30 watching the gate"))
        assertNull(words.countIn("Somebody stood there at 21:30 watching the gate"))
        assertNull(words.countIn("1.5 watching"))
        assertNull(words.countIn("1,20,40 watching"), "half a group")
        assertEquals(1_204, words.countIn("In room 12 watching · 1,204 watching"))
        assertEquals(2_031, words.countIn("In room 2: 2031 watching"))
        assertEquals(12_120_400, words.countIn("1,21,20,400 watching"))
    }

    @Test
    fun aVowelSignIsAPartOfItsWord() {
        val hindi = StreamWords(viewers = listOf("लोग"), chat = listOf("बात"))
        assertEquals(7, hindi.countIn("7 लोग देख रहे हैं"))
        assertNull(hindi.countIn("7 लोगों को नोटिस गया"))
        assertEquals("🎈", hindi.symbolsIn("बात: 🎈"))
        assertNull(hindi.symbolsIn("बातें 🎈"))
        assertNull(hindi.symbolsIn("मेरीबात 🎈"))
    }

    @Test
    fun onlySymbolsAfterTheTitlesWordAreAReaction() {
        assertEquals("🎈🎈", words.symbolsIn("the chat: 🎈🎈"))
        assertEquals("❤️ 👍🏽", words.symbolsIn("The chat fills up · \"❤️ 👍🏽\" · nobody leaves"))
        assertEquals("🎈", words.symbolsIn("Chat: 🎈"), "The word may begin the line")
        assertEquals("🎈", StreamWords(chat = listOf("Publikum")).symbolsIn("das PUBLIKUM: 🎈"))
        assertEquals("👩\u200D🚒", words.symbolsIn("the chat: 👩\u200D🚒"), "Two signs that are one picture")
        assertNull(words.symbolsIn("🎈 before the chat"))
        assertNull(words.symbolsIn("they chatter 🎈"))
        assertNull(words.symbolsIn("the chat: \"open the gate\""))
    }
}
