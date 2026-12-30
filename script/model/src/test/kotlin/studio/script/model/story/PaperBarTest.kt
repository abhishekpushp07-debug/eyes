package studio.script.model.story

import kotlin.test.Test
import kotlin.test.assertEquals

/** A bar is as long as its word is read. */
@Suppress("MagicNumber") // Letters counted by a reader.
internal class PaperBarTest {
    @Test
    fun aSignOrAHalfLetterTakesNoRoomOfItsOwn() {
        val words = listOf("Lee", "पिता", "मीनू", "मित्रा", "लक्ष्मी", "श्री", "रुक्मिणी", "सत्यवती", " राम ")
        assertEquals(listOf(3, 2, 2, 2, 2, 1, 3, 4, 2), words.map { word -> (1..9).single { bar(it).covers(word) } })
    }

    private fun bar(letters: Int): PaperBar = PaperBar.of(listOf("को " + "█".repeat(letters) + " दिया")).single()
}
