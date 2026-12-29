package studio.script.model

import studio.kernel.Graphemes
import studio.script.model.words.P57Words
import studio.script.model.words.P60LetterWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every sentence of the panel is written for one person, and none promises more than the seal does. */
internal class PanelWordsTest {
    private val lines = P57Words.words.lines
    private val spoken =
        lines.flatMap { (key, line) ->
            listOf("$key hinglish" to line.hinglish, "$key hindi" to line.hindi, "$key english" to line.english)
        }

    private val letters =
        P60LetterWords.entries.flatMap { line ->
            listOf("hi-Latn", "hi", "en").map { "$line $it" to line.text(it) }
        }

    @Test
    fun everySentenceIsThereInThreeLanguages() {
        assertEquals(lines.map { it.first }.distinct(), lines.map { it.first })
        assertEquals(emptyList(), spoken.filter { (_, text) -> text.isBlank() || text != text.trim() })
        val latin = lines.filter { (_, line) -> line.hindi.replace(place, "").any { it in 'a'..'z' || it in 'A'..'Z' } }
        assertEquals(emptyList(), latin.map { it.first }, "Hindi is written in its own letters")
        val mixed = lines.filter { (_, line) -> (line.hinglish + line.english).any { it in 'ऀ'..'ॿ' } }
        assertEquals(emptyList(), mixed.map { it.first }, "and nothing else is")
    }

    @Test
    fun noneIsLongerThanAGlance() {
        val long = spoken.filter { (_, text) -> Graphemes.count(text) > GLANCE }
        assertEquals(emptyList(), long)
    }

    @Test
    fun theSameValuesStandInAllThree() {
        fun places(text: String) = place.findAll(text).map { it.value }.toSortedSet()

        for ((key, line) in lines) {
            assertEquals(places(line.english), places(line.hinglish), key)
            assertEquals(places(line.english), places(line.hindi), key)
        }
    }

    @Test
    fun noneSpeaksOfHimAsACase() = assertEquals(emptyList(), saying(OFFICE))

    /** A picture can be taken with a second phone, and a mark can be cut away. No sentence may say otherwise. */
    @Test
    fun nonePromisesMoreThanTheSealDoes() = assertEquals(emptyList(), saying(PROMISES))

    private fun saying(words: Set<String>): List<Pair<String, String>> {
        assertTrue(words.isNotEmpty())
        return (spoken + letters).filter { (_, text) ->
            val said = text.lowercase().split(gap).joinToString(" ", " ", " ")
            words.any { " $it " in said }
        }
    }

    private companion object {
        const val GLANCE = 120
        val place = Regex("""\{[a-z]+}""")
        val gap = Regex("""[^\p{L}\p{M}]+""")
        val OFFICE =
            setOf("user", "users", "data", "consent", "submit", "tester", "testers", "test", "playtest", "feedback") +
                setOf("यूज़र", "डेटा", "सहमति", "टेस्ट", "टेस्टर", "फ़ीडबैक")
        val PROMISES =
            setOf(
                "never",
                "nobody",
                "impossible",
                "secure",
                "safe",
                "always",
                "guarantee",
                "anonymous",
                "secret",
                "no one",
            ) +
                setOf(
                    "kabhi",
                    "hamesha",
                    "surakshit",
                    "gupt",
                    "asambhav",
                    "koi nahi",
                    "कोई नहीं",
                    "कभी",
                    "हमेशा",
                    "सुरक्षित",
                    "गुप्त",
                    "असंभव",
                )
    }
}
