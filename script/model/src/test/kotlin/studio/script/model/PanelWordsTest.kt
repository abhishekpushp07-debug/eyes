package studio.script.model

import studio.kernel.Graphemes
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import studio.script.model.words.P60LetterWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
            LANGUAGES.map { "$line $it" to line.text(it) }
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

    /** Sentences that came out of our own workshop. Somebody who only wants to play has to read them twice. */
    @Test
    fun noneIsClumsy() = assertEquals(emptyList(), saying(CLUMSY))

    /** One line and three lines are told by the same sentence, so the number stands behind it and bends no word. */
    @Test
    fun aCountBendsNoWord() {
        val counted = (spoken + letters).filter { (_, text) -> "{count}" in text && ": {count}" !in text }
        assertEquals(List(LANGUAGES.size) { P57Words.CODE_MORE }, counted.map { (key, _) -> key.substringBefore(' ') })
        val tries = forms(P57PageWords.ROW_MISS_TYPED) + forms(P57PageWords.ROW_MISS_TOOL)
        assertEquals(emptyList(), tries.filter { " try " in heard(it) }, "he is not told to try again")
    }

    /** Nobody says yes to being counted without knowing what a count can still tell of him. */
    @Test
    fun theYesSaysWhatCanBeSeenWhenAllDidTheSame() {
        val expected = listOf("sabne ek hi", "सबने एक ही", "everybody in a group did the same")
        for ((text, words) in forms(P57Words.YES_COUNTS_ALIKE).zip(expected)) {
            assertTrue(" $words " in heard(text), text)
        }
    }

    /** "Noted" is a promise. A phone without room says that it is not, and what helps. */
    @Test
    fun aFullPhoneSaysThatNothingIsNotedAndToComeBack() {
        val expected = listOf(" nah" to "wapas", " नहीं " to "वापस", " not " to "back")
        for ((text, words) in forms(P57Words.LOST_FULL).zip(expected)) {
            val (not, back) = words
            assertTrue(not in heard(text.substringBefore(':')) && " $back " in heard(text), text)
        }
    }

    /** `PanelFile` writes lines for a computer. Whoever is told to read them believes that something is broken. */
    @Test
    fun nobodyIsSentToReadTheFile() {
        for ((text, computer) in forms(P57PageWords.PAGE_SAVE_MORE).zip(listOf("computer", "कंप्यूटर", "computer"))) {
            assertTrue(" $computer " in heard(text), text)
            assertFalse(listOf("padh", "khol", "पढ़", "खोल", "read", "open").any { " $it " in heard(text) }, text)
        }
    }

    /** A gear in the phone of the story leads to his page. "The settings" alone are those of his own phone. */
    @Test
    fun theLetterLeadsHimToTheSettingsOfTheApp() {
        for ((at, language) in LANGUAGES.withIndex()) {
            val way = P57Words.WAY[at]
            val text = heard(P60LetterWords.SEND.text(language))
            assertEquals(way, way.filter { " $it " in text }.sortedBy(text::indexOf), text)
            val all = heard(P60LetterWords.entries.joinToString(" ") { it.text(language) })
            assertEquals(ONCE, all.split(" ${way.last().substringAfterLast(' ')} ").size.dec(), all)
        }
    }

    /** The ring bears no name on the screen. The door and the letter say with the same words what it is and where. */
    @Test
    fun theDoorAndTheLetterShowHimTheSameRing() {
        for ((at, language) in LANGUAGES.withIndex()) {
            for (text in listOf(forms(P57Words.YES_COUNTS_RING)[at], P60LetterWords.LOST.text(language))) {
                assertEquals(emptyList(), P57Words.RING[at].filterNot { Regex(" $it ") in heard(text) }, text)
            }
        }
    }

    /** What he taps stays on his phone. Whoever is not told what to do with the file believes that he was heard. */
    @Test
    fun hisPageAndTheLetterSayWhoTheFileIsFor() {
        val page = forms(P57PageWords.PAGE_SAVE_SEND).zip(listOf("bhej" to "code", "भेज" to "कोड", "send" to "code"))
        assertEquals(emptyList(), page.filterNot { (text, to) -> to.toList().all { " $it " in heard(text) } })
        for ((language, me) in LANGUAGES.zip(P57Words.TO_ME)) {
            val text = P60LetterWords.SEND.text(language)
            assertTrue(" $me " in heard(text) && "\"{page}\"" in text && "\"{save}\"" in text, text)
        }
    }

    private fun saying(words: Set<String>): List<Pair<String, String>> {
        assertTrue(words.isNotEmpty())
        return (spoken + letters).filter { (_, text) -> words.any { " $it " in heard(text) } }
    }

    private fun heard(text: String) = text.lowercase().split(gap).joinToString(" ", " ", " ")

    /** `WORDS.md`: he is called like a friend. The letter is the first he reads of us, and the door the second. */
    @Test
    fun theLetterAndTheAppCallHimTheSame() {
        val names = P57Words.TOO_POLITE.joinToString("|")
        // "By itself" is said with the same word.
        val byItself = Regex("(apne|अपने) ($names)")
        val polite = (spoken + letters).filter { (_, text) -> Regex(" ($names)") in heard(text).replace(byItself, "") }
        assertEquals(emptyList(), polite)
    }

    /** A new phone is not the only reason: his phone can lose the key, and he can leave and come back. */
    @Test
    fun theLetterDoesNotSayWhenTheAppWillAsk() {
        val asks = forms(P57Words.DOOR_KEY).zip(P57Words.SAME)
        for ((index, pair) in asks.withIndex()) {
            val (door, same) = pair
            val letter = heard(P60LetterWords.SAME_CODE.text(LANGUAGES[index]))
            assertTrue(" $same " in heard(door) && " $same " in letter, "$door $letter")
            assertFalse(listOf("sirf", "phone", "सिर्फ़", "फ़ोन", "only").any { " $it " in letter }, letter)
        }
    }

    /** A day that was built differently begins again, and his page tells him so. The letter may not promise more. */
    @Test
    fun theNextLetterSaysThatADayMayBeginAgain() {
        val again = forms(P57PageWords.ROW_BROKEN_RESTARTED).zip(listOf("din", "दिन", "day"))
        for ((index, pair) in again.withIndex()) {
            val (row, day) = pair
            val letter = P60LetterWords.BACK.text(LANGUAGES[index])
            assertTrue(listOf(row, letter).all { " $day " in heard(it) }, letter)
        }
    }

    /** The app takes away what it holds. A page that he saved himself lies where he put it, and only he deletes it. */
    @Test
    fun whoeverLeavesHearsThatHisOwnFileStays() {
        val kept = forms(P57PageWords.GONE_STAYS).zip(listOf("file", "फ़ाइल", "file"))
        assertEquals(emptyList(), kept.filterNot { (text, file) -> " $file " in heard(text) })
        val gone = forms(P57PageWords.GONE_WHAT).zip(listOf("app", "ऐप", "app"))
        assertEquals(emptyList(), gone.filterNot { (text, app) -> " $app " in heard(text) }, "not: from the phone")
    }

    private fun forms(key: String) = lines.toMap().getValue(key).let { listOf(it.hinglish, it.hindi, it.english) }

    private companion object {
        const val GLANCE = 120
        const val ONCE = 1

        /** "Key" belongs here too: he was given a code, and nobody ever told him of a key. */
        val CLUMSY =
            setOf("sign", "signs", "fell over", "passed by", "single clear", "saaf code", "एक साफ़") +
                setOf("key", "keys", "chaabi", "चाबी")
        val LANGUAGES = listOf("hi-Latn", "hi", "en")
        val place = Regex("""\{[a-z]+}""")
        val gap = Regex("""[^\p{L}\p{M}]+""")
        val OFFICE =
            setOf("user", "users", "data", "consent", "submit", "tester", "testers", "test", "playtest", "feedback") +
                setOf("यूज़र", "डेटा", "सहमति", "टेस्ट", "टेस्टर", "फ़ीडबैक") + setOf("panel", "build", "पैनल", "बिल्ड")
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
                    "कोई नहीं",
                    "कभी",
                    "हमेशा",
                    "सुरक्षित",
                    "गुप्त",
                    "असंभव",
                )
    }
}
