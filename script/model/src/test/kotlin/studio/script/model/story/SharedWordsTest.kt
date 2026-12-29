package studio.script.model.story

import studio.kernel.Fold
import studio.kernel.Rng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // The words are the numbers.
internal class SharedWordsTest {
    private fun shared(
        came: String,
        mine: String,
    ) = sharedWords(came, mine).map { came.substring(it.here) to mine.substring(it.there) }

    @Test
    fun theWordsComeBackInAnotherOrderAndTheHourGivesTheVersionAway() {
        val came = "Suna, saade nau baje pier pe koi aa raha"
        assertEquals(
            listOf("saade nau baje" to "saade nau baje.", "pier pe" to "Pier pe,"),
            shared(came, "Pier pe, saade nau baje. Akele aana."),
        )
        assertEquals(
            listOf("nau baje" to "nau baje.", "pier pe" to "Pier pe,"),
            shared(came, "Pier pe, nau baje. Akele aana."),
        )
    }

    @Test
    fun hindiCaseAndPunctuationMeetAndTheMarkIsTheWholeWordOfTheOriginal() {
        assertEquals(listOf("रात नौ बजे" to "रात नौ बजे!"), shared("वो रात नौ बजे आएगा", "हाँ, रात नौ बजे!"))
        assertEquals(listOf("HALF PAST" to "half-past"), shared("HALF PAST", "half-past"))
        assertEquals(listOf("21:30" to "21.30"), shared("so 21:30 it is", "at 21.30"))
        assertEquals(listOf("🔑 stone" to "🔑 stone"), shared("🔑 stone", "under it: 🔑 stone"))
    }

    @Test
    fun aVowelSignOrACoinMakesAnotherWord() {
        assertEquals(emptyList(), shared("पिताजी आएंगे", "पतिजी"))
        assertEquals(emptyList(), shared("₹5000", "$5000"))
        assertEquals(listOf("मेरे पिताजी" to "मेरे पिताजी!"), shared("कल मेरे पिताजी आएंगे", "मेरे पिताजी!"))
    }

    @Test
    fun aSignAtAnotherLetterIsAnotherWord() {
        for ((one, other) in listOf("चला" to "चाल", "काम" to "कमा", "कली" to "कील", "पता" to "पात")) {
            assertEquals(emptyList(), shared("घर $one", "घर $other"), "$one $other")
        }
    }

    @Test
    fun aWordInAPairIsStillTheWord() =
        assertEquals(1, shared("माता-पिता यहीं", "हम पिता यहीं").size, "two words in a row")

    @Test
    fun aHeartIsNoVowel() {
        assertEquals(listOf("Nine sharp❤️" to "nine sharp"), shared("Nine sharp❤️", "nine sharp"))
        assertEquals(listOf("shed 5️⃣" to "shed 5"), shared("shed 5️⃣", "shed 5"))
    }

    @Test
    fun aSignWithASpaceIsStillTheSign() {
        assertEquals(emptyList(), shared("₹ 500", "$ 500"))
        assertEquals(1, shared("₹ 500", "₹500").size)
    }

    @Test
    fun sameWordsInTwoCodings() = assertEquals(1, shared("ज़रूर कल", "\u091C\u093Cरूर कल").size)

    @Test
    fun capitalsWithASign() = assertEquals(1, shared("ÉTÉ LÀ", "été là").size)

    @Test
    fun aJoinerIsNoLetter() = assertEquals(1, sharedWords("क्\u200Dया हुआ", "क्या हुआ").size)

    @Test
    fun twoLettersWithTwoSignsTellNothing() = assertEquals(emptyList(), sharedWords("पिता!", "मेरे पिता?"))

    @Test
    fun aSingleShortWordIsNoTraceAndALongOneIs() {
        assertEquals(emptyList(), shared("fine ok", "ok bye"))
        assertEquals(emptyList(), shared("", "anything at all"))
        assertEquals(listOf("lantern" to "Lantern,"), shared("a red lantern", "Lantern, blue"))
        assertEquals(listOf("one two one" to "one two one"), shared("one two one", "one two one"))
    }

    @Test
    fun bothDirectionsAgreeAndNoWordIsLitTwice() {
        var rng = Rng(SEED)
        repeat(PAIRS) {
            val (here, next) = sentence(rng)
            val (there, after) = sentence(next)
            rng = after
            val found = sharedWords(here, there)
            assertEquals(found.map { it.there to it.here }, sharedWords(there, here).map { it.here to it.there })
            for (run in found) {
                assertEquals(Fold.tokens(here.substring(run.here)), Fold.tokens(there.substring(run.there)))
                assertTrue(here.getOrElse(run.here.last.inc()) { ' ' } == ' ', "cut inside a word: $here $run")
            }
            assertEquals(found.sumOf { it.here.count() }, found.flatMap { it.here }.toSet().size)
        }
    }

    private fun sentence(from: Rng): Pair<String, Rng> {
        var (size, rng) = from.nextInt(LONGEST)
        val words =
            List(size) {
                val (word, next) = rng.pick(bank)
                rng = next
                word.orEmpty()
            }
        return words.joinToString(" ") to rng
    }

    private companion object {
        const val SEED = 53L
        const val PAIRS = 1_000
        const val LONGEST = 14
        val bank = listOf("the", "pier,", "nine", "at", "at", "Lantern", "नौ", "बजे", "ok", "7")
    }
}
