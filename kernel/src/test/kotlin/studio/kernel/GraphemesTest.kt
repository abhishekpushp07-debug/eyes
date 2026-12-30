package studio.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GraphemesTest {
    @Test
    fun modifiersFlagsKeycapsAndJoinersStayWhole() {
        val clusters = listOf("🙏", "🙏🏾", "🇮🇳", "👩🏽‍💻", "👨‍👩‍👧‍👦", "❤️", "1️⃣", "🫡")
        for (emoji in clusters) {
            assertEquals(ONE, Graphemes.count(emoji))
            assertEquals("ab$emoji", Graphemes.take("ab" + emoji, THREE))
            assertEquals("ab$emoji", Graphemes.take("ab" + emoji + "c", THREE))
            assertTrue(Graphemes.isEmojiOnly(emoji))
        }
        assertEquals(clusters.size, Graphemes.count(clusters.joinToString("")))
    }

    @Test
    fun edgesAndCombiningMarks() {
        assertEquals(NONE, Graphemes.count(""))
        assertEquals("", Graphemes.take("abc", NONE))
        assertEquals("", Graphemes.take("🙏", -ONE))
        assertEquals("🙏", Graphemes.take("🙏", THREE))
        assertEquals("e\u0301", Graphemes.take("e\u0301x", ONE))
        assertEquals(ONE, Graphemes.count("\r\n"))
    }

    /** Counted by eye. The same words were counted by the regular expressions of ICU 74, which Android uses, with one result. */
    @Test
    @Suppress("MagicNumber")
    fun aLetterIsWhatAReaderSeesOnEveryDevice() {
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
                "राष्ट्र" to 2,
                "पंक्ति" to 2,
                "दफ़्तर" to 3,
                "भवन् है" to 5,
                "न्," to 2,
                "क्a" to 2,
                "क्\u200Dष" to 1,
                "क्\u200Cष" to 2,
                "\u200Dक" to 2,
                "রক্ষা" to 2,
                "રક્ષા" to 2,
                "ରକ୍ଷା" to 2,
                "రక్షా" to 2,
                "രക്ഷ" to 2,
                "தமிழ்" to 3,
                "பக்கம்" to 4,
                "👩‍👩‍👧 a" to 3,
            )
        for ((text, count) in seen) {
            val letters = Graphemes.split(text)
            assertEquals(count, letters.size, "$letters")
            assertEquals(count, Graphemes.count(text), text)
            assertEquals(text, letters.joinToString(""))
            for (index in 0..count) assertEquals(letters.take(index).joinToString(""), Graphemes.take(text, index))
        }
    }

    @Test
    fun largeEmojiRequireOneToThreeAndNoOtherText() {
        assertTrue(Graphemes.isEmojiOnly("🇮🇳👩🏽‍💻🙏"))
        for (input in listOf("", "ok🙏", "🙏 ", "1", "a", "🙏🙏🙏🙏", "🏽", "🇮", "🙏\u200d", "©\ufe0e")) {
            assertFalse(Graphemes.isEmojiOnly(input))
        }
    }

    @Test
    fun versionsAreIndependentOfTheHostCharacterDatabase() {
        // The 24 distinct emoji bases observed across six episodes, grouped by the UTS #51 Emoji major.
        checkEmoji(NONE, "2714 2728 2B50 1F305 1F337 1F339 1F33C 1F440 1F447 1F480")
        checkEmoji(NONE, "1F602 1F605 1F60C 1F622 1F62D 1F648 1F64F")
        checkEmoji(ONE, "1F31E 1F62C 1F642 1F644")
        checkEmoji(THREE, "1F942")
        checkEmoji(FOURTEEN, "1F979 1FAE1")
        assertNull(EmojiTable.unicodeVersion('a'.code))
        assertNull(EmojiTable.unicodeVersion(-ONE))
    }

    private fun checkEmoji(
        version: Int,
        points: String,
    ) {
        for (hex in points.split(' ')) {
            val point = hex.hexToInt()
            val emoji = Character.toChars(point).concatToString()
            assertEquals(version, EmojiTable.unicodeVersion(point), hex)
            assertEquals(ONE, Graphemes.count(emoji), hex)
            assertTrue(Graphemes.isEmojiOnly(emoji), hex)
            assertEquals(emoji, Graphemes.take("${emoji}x", ONE), hex)
            assertEquals(listOf("a", emoji, "b"), Fold.tokens("a${emoji}b"), hex)
        }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val THREE = 3
        const val FOURTEEN = 14
    }
}
