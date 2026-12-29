package studio.app

import org.junit.Test
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.Words
import studio.script.model.words.P65Words
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

internal class TitleLexiconTest {
    @Test
    fun missingAndEmptyOverridesReuseDefaults() {
        assertSame(Lexicons.defaults, titleLexicon(null))
        assertSame(Lexicons.defaults, titleLexicon(emptyMap()))
    }

    @Test
    fun installedTemplatesKeepNewKeysWithoutRequestingSpellingSuggestions() {
        val templates = mapOf(LexKeys.LIVE_SEND to "Enviar", "future.greeting" to "Hola, {name}")
        val overrides =
            object : Map<String, String> by templates {
                override val keys: Set<String> get() = error("Boot requested spelling diagnostics")
            }
        val words = titleLexicon(overrides)
        assertEquals("Enviar", words.text(LexKeys.LIVE_SEND))
        assertEquals("Hola, Ada", words.text("future.greeting", "name" to "Ada"))
        assertEquals(Lexicons.defaults.text(LexKeys.LIVE_FINISH), words.text(LexKeys.LIVE_FINISH))
    }

    @Test
    fun aTitlesOwnWordsLieOverTheLanguageOfTheTitle() {
        val base = Words.of("hi-Latn")
        assertSame(base, titleLexicon(null, base))
        val words = titleLexicon(mapOf(P65Words.TEXT to "Khud padho"), base)
        assertEquals("Khud padho", words.text(P65Words.TEXT))
        assertEquals(base.text(P65Words.SLOW), words.text(P65Words.SLOW))
        assertNotEquals(Lexicons.defaults.text(P65Words.SLOW), words.text(P65Words.SLOW))
    }
}
