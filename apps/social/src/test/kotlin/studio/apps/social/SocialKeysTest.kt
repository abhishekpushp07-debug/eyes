package studio.apps.social

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SocialKeysTest {
    private val languages = listOf(SampleWords.english, SampleWords.hindi, SampleWords.hinglish)
    private val places = Regex("""\{[^{}]+}""")

    @Test
    fun everyKeyOfTheAppHasWordsInThreeLanguages() {
        val keys =
            SocialKeys::class.java.declaredFields
                .filter { it.type == String::class.java }
                .map { it.apply { isAccessible = true }.get(null) as String }
        assertTrue(keys.isNotEmpty())
        assertEquals(keys.distinct(), keys)
        for (words in languages) assertEquals(emptyList(), keys.filter { words[it].isNullOrBlank() })
    }

    @Test
    fun everyLanguageFillsTheSamePlaces() {
        for ((key, english) in SampleWords.english) {
            val expected = places.findAll(english).map { it.value }.toSet()
            for (words in languages) {
                val found = places.findAll(words.getValue(key)).map { it.value }.toSet()
                assertEquals(expected, found, key)
            }
        }
    }
}
