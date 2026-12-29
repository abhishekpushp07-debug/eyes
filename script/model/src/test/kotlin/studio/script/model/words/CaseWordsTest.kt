package studio.script.model.words

import studio.script.model.Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How many papers a case takes is the riddle, so no word at the table may hint at it. */
internal class CaseWordsTest {
    private val keys = P72Words.words.lines.map { it.first }

    private fun counted(
        language: String,
        lines: List<String>,
    ): List<String> =
        lines.filter { line ->
            val words = line.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+"))
            words.any { it in NUMBERS.getValue(language) || it.any(Char::isDigit) }
        }

    @Test
    fun everyWordIsThereInThreeLanguagesAndNoneCounts() {
        for (language in NUMBERS.keys) {
            val lexicon = Words.of(language).snapshot()
            val lines = keys.map(lexicon::getValue)
            assertTrue(lines.isNotEmpty() && lines.none(String::isBlank))
            assertEquals(emptyList(), counted(language, lines), language)
        }
    }

    @Test
    fun aCountIsFoundInEveryLanguage() {
        for ((language, bad) in listOf("en" to "Two are missing", "hi-Latn" to "Do kaagaz", "hi" to "दो काग़ज़")) {
            val lines = listOf(bad, "Lay 2 papers", "२ काग़ज़")
            assertEquals(lines, counted(language, lines + "Lay it here"))
        }
    }

    private companion object {
        val NUMBERS =
            mapOf(
                "en" to "one two three four five six seven eight nine ten both pair",
                "hi-Latn" to "ek do teen chaar paanch chhah saat aath nau das dono",
                "hi" to "एक दो तीन चार पाँच छह सात आठ नौ दस दोनों",
            ).mapValues { it.value.split(' ').toSet() }
    }
}
