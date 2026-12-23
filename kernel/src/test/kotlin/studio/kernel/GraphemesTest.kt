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
        assertEquals(FOURTEEN, EmojiTable.unicodeVersion("🫡".codePointAt(NONE)))
        assertEquals(FOURTEEN, EmojiTable.unicodeVersion("🥹".codePointAt(NONE)))
        assertEquals(THREE, EmojiTable.unicodeVersion("🥂".codePointAt(NONE)))
        assertEquals(NONE, EmojiTable.unicodeVersion("🙏".codePointAt(NONE)))
        assertNull(EmojiTable.unicodeVersion('a'.code))
        assertNull(EmojiTable.unicodeVersion(-ONE))
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val THREE = 3
        const val FOURTEEN = 14
    }
}
