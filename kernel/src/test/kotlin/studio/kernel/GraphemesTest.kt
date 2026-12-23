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
