package studio.script.model

import studio.script.model.words.P63Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A phase can name a key and forget its words. Then the phone shows the key itself in angle brackets. */
internal class WordKeysTest {
    @Test
    fun everyKeyOfAPhaseHasItsWordsInThreeLanguages() {
        val keys = (FIRST until FIRST + Words.phases.size).flatMap(::keys)
        assertTrue(P63Words.STREAM_IDLE in keys, keys.toString())
        for (language in listOf("hi-Latn", "hi", "en")) {
            val words = Words.of(language)
            assertEquals(emptyList(), keys.filter { words.text(it) == "<$it>" }, language)
        }
    }

    /** Every constant that the object itself declares, no list to keep by hand. One with a space in it holds words, not a key. */
    private fun keys(phase: Int): List<String> =
        Class
            .forName("studio.script.model.words.P${phase}Words")
            .declaredFields
            .filter { it.type == String::class.java }
            .map { it.get(null) as String }
            .filter { ' ' !in it }

    private companion object {
        const val FIRST = 51
    }
}
