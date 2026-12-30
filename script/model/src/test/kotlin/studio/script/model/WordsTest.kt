package studio.script.model

import studio.kernel.Lexicon
import studio.script.model.words.Line
import studio.script.model.words.P65Words
import studio.script.model.words.PhaseWords
import java.io.File
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val slot = Regex("""\{[^{}]+\}""")
private val devanagari = Regex("""\p{IsDevanagari}""")
private val latinWord = Regex("""\p{IsLatin}{2,}""")
private val foreignDigit = Regex("""[\p{Nd}&&[^0-9]]""")
private val key = Regex("[a-z]+([.][a-z0-9]+)+")

internal class WordsTest {
    private val engineKeys = Lexicons.defaults.snapshot().keys

    @Test
    fun everyWordOfEveryPhaseKeepsTheRules() {
        assertEquals(emptyList(), faults(Words.phases, engineKeys))
    }

    @Test
    fun everyRuleCatchesItsOwnMistake() {
        val good = Line("{n} log", "{n} लोग", "{n} people")
        val phases =
            listOf(
                PhaseWords(
                    "a.",
                    "a.good" to good,
                    "a.good" to good,
                    LexKeys.CHAT_TITLE to good,
                    "a.blank" to Line("log", "लोग", " "),
                    "a.slots" to Line("{n} log", "लोग", "{n} people"),
                    "a.latin" to Line("log", "log", "people"),
                    "a.script" to Line("लोग", "लोग", "people"),
                    "a.half" to Line("Door raho", "Door रहो", "Stay back"),
                    "a.digit" to Line("2 log", "२ लोग", "2 people"),
                    "a.signs" to Line("{n} · {m}", "{n} · {m}", "{n} · {m}"),
                ),
                PhaseWords("b.", "a.latin" to good),
            )
        val expected =
            listOf(
                "a.good: defined twice",
                "${LexKeys.CHAT_TITLE}: does not begin with a.",
                "${LexKeys.CHAT_TITLE}: defined twice",
                "a.blank: a form is blank",
                "a.slots: the placeholders differ",
                "a.latin: the Hindi form is not in Devanagari",
                "a.script: the Hinglish or English form is in Devanagari",
                "a.half: the Hindi form has a word in Latin letters",
                "a.digit: a digit is not one of 0 to 9",
                "a.latin: does not begin with b.",
                "a.latin: defined twice",
            )
        assertEquals(expected, faults(phases, engineKeys))
    }

    /** Without a line the phone shows `<field.raid.door>`. The compiler cannot see it, for a key is only a text. */
    @Test
    fun everyKeyThatHasANameHasItsLine() {
        val place = File(Words::class.java.protectionDomain.codeSource.location.toURI())
        val files = place.resolve("studio/script/model/words").listFiles().orEmpty().map { it.name.removeSuffix(".class") }
        assertTrue("P65Words" in files, "the words lie in $place")
        val named =
            files
                .flatMap { Class.forName("studio.script.model.words.$it").declaredFields.asList() }
                .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
                .map { it.apply { isAccessible = true }.get(null) as String }
                .filter(key::matches)
        assertTrue(P65Words.AT in named)
        assertEquals(emptyList(), named.filterNot { it in Words.keys })
    }

    @Test
    fun noEnglishFormIsHinglish() {
        assertEquals(emptyList(), hinglishInEnglish(Words.phases))
        val which = "a.which" to Line("Paas ya door?", "पास या दूर?", "Close or far?")
        val watch = "a.watch" to Line("Dekhte raho", "देखते रहो", "Keep watching")
        val near = "a.near" to Line("Paas raho", "पास रहो", "Paas raho")
        val photo = "a.photo" to Line("Photo", "फ़ोटो", "Photo")
        assertEquals(listOf("a.near"), hinglishInEnglish(listOf(PhaseWords("a.", which, watch, near, photo))))
    }

    @Test
    fun everyPhaseIsListedUnderItsOwnPrefix() {
        val prefixes = Words.phases.map { it.prefix }
        assertEquals((FIRST..LAST).count(), prefixes.toSet().size)
        assertTrue(prefixes.all { it.matches(Regex("[a-z]+[.]")) })
    }

    @Test
    fun theLanguageTagChoosesTheForm() {
        fun door(tag: String?) = Words.of(tag).text(P65Words.DOOR, "name" to "Jo", "door" to "Gate 2")
        assertEquals(listOf("Gate 2 pe Jo"), listOf("hi-Latn-IN", "hi-Latn", "HI-latn").map(::door).distinct())
        assertEquals(listOf("Gate 2 पर Jo"), listOf("hi", "hi-IN", "hi-Deva-IN").map(::door).distinct())
        assertEquals(listOf("Jo at the Gate 2"), listOf(null, "", "en", "en-IN", "hil", "ta").map(::door).distinct())
    }

    @Test
    fun aTitleOverridesAWordWithoutAWarningAndATypoFindsIt() {
        val own = mapOf(P65Words.SLOW to "No hurry")
        assertTrue(Lexicons.layered(own).warnings.isEmpty())
        val words = Lexicon.layered(Words.of("hi-Latn"), Lexicon(own))
        assertEquals("No hurry", words.text(P65Words.SLOW))
        assertEquals("Gate 2 pe Jo", words.text(P65Words.DOOR, "name" to "Jo", "door" to "Gate 2"))
        val typo = Lexicons.layered(mapOf("field.form.slwo" to "x"))
        assertContains(typo.warnings.single().message, P65Words.SLOW)
    }

    /** The compiler writes the defaults into every title pack, and the world takes its words from there. */
    @Test
    fun noWordReachesThePackOrTheStoryState() {
        assertTrue(P65Words.SLOW in Words.keys)
        assertEquals(emptySet(), engineKeys intersect Words.keys)
        assertEquals(engineKeys + Words.keys, Words.of("hi").snapshot().keys)
        assertEquals("typing…", Words.of("hi").text(LexKeys.CHAT_TYPING))
    }

    private fun faults(
        phases: List<PhaseWords>,
        taken: Set<String>,
    ): List<String> {
        val seen = taken.toMutableSet()
        return phases.flatMap { phase ->
            phase.lines.flatMap { (key, line) ->
                listOfNotNull(
                    "does not begin with ${phase.prefix}".takeUnless {
                        key.startsWith(phase.prefix) || key.startsWith(TOOL_MISS)
                    },
                    "defined twice".takeUnless { seen.add(key) },
                ).plus(line.faults()).map { "$key: $it" }
            }
        }
    }

    /**
     * The keys whose English was copied from beside it. A word is Hinglish when another line says it there and no other
     * line in English. One may be chance ("Log out"), two of them or more than half are not.
     */
    private fun hinglishInEnglish(phases: List<PhaseWords>): List<String> {
        val lines = phases.flatMap { it.lines.asList() }
        val said = lines.map { (_, line) -> line.hinglish.words() to line.english.words() }
        val hinglish = said.flatMap { (first, english) -> first - english }.toSet()
        val english = said.flatMap { it.second }.groupingBy { it }.eachCount()
        return lines.zip(said) { (key), (_, own) ->
            val copied = own.count { it in hinglish && english[it] == ONCE }
            key.takeIf { copied > ONCE || copied + copied > own.size }
        }.filterNotNull()
    }

    private fun String.words() =
        latinWord.findAll(slot.replace(this, " ")).map { it.value.lowercase() }.toSet()

    private fun Line.faults(): List<String> {
        val forms = listOf(hinglish, hindi, english)
        val slots = forms.map { form -> slot.findAll(form).map { it.value }.toSet() }
        val letters = slot.replace(hindi, "").any(Char::isLetter)
        return listOfNotNull(
            "a form is blank".takeIf { forms.any(String::isBlank) },
            "the placeholders differ".takeIf { slots.distinct() != listOf(slots.first()) },
            "the Hindi form is not in Devanagari".takeIf { letters && !devanagari.containsMatchIn(hindi) },
            "the Hinglish or English form is in Devanagari".takeIf { devanagari.containsMatchIn(hinglish + english) },
            "the Hindi form has a word in Latin letters".takeIf {
                devanagari.containsMatchIn(hindi) && latinWord.containsMatchIn(slot.replace(hindi, ""))
            },
            "a digit is not one of 0 to 9".takeIf { forms.any(foreignDigit::containsMatchIn) },
        )
    }

    private companion object {
        /** The shell looks for this word by the name of the tool, so it cannot carry the prefix of a phase. */
        const val TOOL_MISS = "tool.miss."
        const val ONCE = 1
        const val FIRST = 51
        const val LAST = 75
    }
}
