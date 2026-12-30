package studio.script.model

import studio.script.model.words.P63Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A phase can name a key and forget its words. Then the phone shows the key itself in angle brackets. */
internal class WordKeysTest {
    private val keys = (FIRST until FIRST + Words.phases.size).flatMap(::declared)

    @Test
    fun everyKeyOfAPhaseHasItsWordsInThreeLanguages() {
        assertTrue(P63Words.STREAM_IDLE in keys, keys.toString())
        for (language in languages) {
            val words = Words.of(language)
            assertEquals(emptyList(), keys.filter { words.text(it) == "<$it>" }, language)
        }
    }

    /** A line that has lost its {time} still reads well, and the player never learns the minute. */
    @Test
    fun everyLanguageSaysTheSameFacts() {
        val lines = languages.map(Words::of)
        val uneven =
            keys.filter { key ->
                val facts = lines.map { words -> fact.findAll(words.text(key)).map { it.value }.toSet() }
                facts.any { it != facts.first() }
            }
        assertEquals(emptyList(), uneven)
        assertTrue(keys.any { fact.containsMatchIn(lines.first().text(it)) })
    }

    /** Every constant that the object itself declares, no list to keep by hand. One with a space in it holds words, not a key. */
    private fun declared(phase: Int): List<String> =
        Class
            .forName("studio.script.model.words.P${phase}Words")
            .declaredFields
            .filter { it.type == String::class.java }
            .map { it.get(null) as String }
            .filter { ' ' !in it }

    private companion object {
        const val FIRST = 51
        val languages = listOf("hi-Latn", "hi", "en")
        val fact = Regex("""\{[^{}]+\}""")
    }
}
