package studio.script.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val MEDIA_KEYS = 31

internal class MediaLexiconTest {
    @Test
    fun mediaKeysHaveDistinctDefaultsAndAreRecognizedByTheCompiler() {
        val keys =
            LexKeys::class.java.fields
                .filter { it.name.startsWith("MEDIA_") }
                .map { it.get(null) as String }
        assertEquals(MEDIA_KEYS, keys.distinct().size)
        assertEquals("Show in chat", Lexicons.defaults.text(LexKeys.MEDIA_SHOW_IN_CHAT))
        for (key in keys) {
            val value = Lexicons.defaults.text(key)
            assertTrue(value.isNotBlank())
            assertNotEquals("<$key>", value)
        }
        val overrides = keys.associateWith { "Translated" }
        assertTrue(Lexicons.layered(overrides).warnings.isEmpty())
        assertEquals(" · ", Lexicons.defaults.text(LexKeys.MEDIA_SEPARATOR))
    }

    @Test
    fun captionsStayLiteralEvenIfTheyContainTemplateSyntax() {
        val words = Lexicons.layered(mapOf(LexKeys.MEDIA_CAPTION to "{caption} ({phrase})")).value
        val caption = words.text(LexKeys.MEDIA_CAPTION, "caption" to "{phrase}", "phrase" to "Picture")
        assertEquals("{phrase} (Picture)", caption)
        assertEquals("Voice note 0:06", words.text(LexKeys.MEDIA_VOICE_DURATION, "duration" to "0:06"))
    }
}
