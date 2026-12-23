package studio.script.model

import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LexiconsTest {
    private val keys =
        LexKeys::class.java.fields
            .filter { it.type == String::class.java }
            .map { it.get(null) as String }

    @Test
    fun everyConstantHasADistinctKeyAndAnEnglishDefault() {
        assertTrue(keys.isNotEmpty())
        assertEquals(keys.size, keys.distinct().size)
        for (key in keys) {
            val text = Lexicons.defaults.text(key)
            assertTrue(text.isNotBlank())
            assertNotEquals("<$key>", text)
        }
        assertEquals("typing…", Lexicons.defaults.text(LexKeys.CHAT_TYPING))
        assertEquals("last seen 10:15", Lexicons.defaults.text(LexKeys.CHAT_LAST_SEEN, "when" to "10:15"))
        assertEquals("This message was deleted", Lexicons.defaults.text(LexKeys.CHAT_DELETED))
    }

    @Test
    fun titleChangesOnlyTheSuppliedKey() {
        val result = Lexicons.layered(mapOf(LexKeys.EVIDENCE_TITLE to "Exhibits"))
        assertTrue(result.warnings.isEmpty())
        val changed = keys.filter { result.value.text(it) != Lexicons.defaults.text(it) }
        assertEquals(listOf(LexKeys.EVIDENCE_TITLE), changed)
        assertEquals("Exhibits", result.value.text(LexKeys.EVIDENCE_TITLE))
        assertEquals("Evidence", Lexicons.defaults.text(LexKeys.EVIDENCE_TITLE))
    }

    @Test
    fun unknownKeySuggestsTheNearestSpelling() {
        val result = Lexicons.layered(mapOf("chat.typng" to "…"))
        val warning = result.warnings.single()
        assertEquals(Severity.WARNING, warning.severity)
        assertEquals(ProblemCode.SEMANTIC_LEXICON_KEY_UNKNOWN, warning.code)
        assertContains(warning.message, LexKeys.CHAT_TYPING)
        assertEquals("…", result.value.text("chat.typng"))
    }
}
