package studio.script.model

import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val STORY_WORDS = 25

class LexiconsTest {
    private val keys =
        LexKeys::class.java.fields
            .filter { it.type == String::class.java }
            .map { it.get(null) as String }

    /** Every saved world carries these words, so one more changes the hash of every title. New labels go into ChatWords. */
    @Test
    fun noNewLabelGetsIntoSavedWorlds() {
        assertEquals(STORY_WORDS, Lexicons.storyWords(keys.associateWith { Lexicons.defaults.text(it) }).size)
    }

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
    fun paperMarginsRetainAllFourSidesInReadingOrder() {
        val margins =
            Lexicons.defaults.text(
                LexKeys.COMPARE_PAPER_EDGES,
                "top" to "5%",
                "right" to "4%",
                "bottom" to "3%",
                "left" to "2%",
            )
        assertEquals("Top 5%\nRight 4%\nBottom 3%\nLeft 2%", margins)
    }

    @Test
    fun singularSearchCountCanBeTranslatedIndependently() {
        val one = LexKeys.SEARCH_COUNT_ONE
        assertEquals("search.count.one", one)
        assertEquals("1 result", Lexicons.defaults.text(one, "count" to "1"))
        val translated = Lexicons.layered(mapOf(one to "{count} match"))
        assertTrue(translated.warnings.isEmpty())
        assertEquals("1 match", translated.value.text(one, "count" to "1"))
        assertEquals("2 results", translated.value.text(LexKeys.SEARCH_COUNT, "count" to "2"))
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
