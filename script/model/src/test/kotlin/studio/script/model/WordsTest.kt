package studio.script.model

import studio.kernel.Lexicon
import studio.script.model.words.Line
import studio.script.model.words.P65Words
import studio.script.model.words.PhaseWords
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val slot = Regex("""\{[^{}]+\}""")
private val devanagari = Regex("""\p{IsDevanagari}""")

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
                "a.latin: does not begin with b.",
                "a.latin: defined twice",
            )
        assertEquals(expected, faults(phases, engineKeys))
    }

    @Test
    fun everyPhaseIsListedUnderItsOwnPrefix() {
        val prefixes = Words.phases.map { it.prefix }
        assertEquals((FIRST..LAST).count(), prefixes.toSet().size)
        assertTrue(prefixes.all { it.matches(Regex("[a-z]+[.]")) })
    }

    @Test
    fun theLanguageTagChoosesTheForm() {
        fun slow(tag: String?) = Words.of(tag).text(P65Words.SLOW)
        assertEquals(listOf("Aaram se chalo"), listOf("hi-Latn-IN", "hi-Latn", "HI-latn").map(::slow).distinct())
        assertEquals(listOf("आराम से चलो"), listOf("hi", "hi-IN", "hi-Deva-IN").map(::slow).distinct())
        assertEquals(listOf("Take it slow"), listOf(null, "", "en", "en-IN", "hil", "ta").map(::slow).distinct())
        val door = Words.of("hi-Latn").text(P65Words.DOOR, "name" to "Jo", "door" to "Gate 2")
        assertEquals("Gate 2 pe Jo", door)
    }

    @Test
    fun aTitleOverridesAWordWithoutAWarningAndATypoFindsIt() {
        val own = mapOf(P65Words.SLOW to "No hurry")
        assertTrue(Lexicons.layered(own).warnings.isEmpty())
        val words = Lexicon.layered(Words.of("hi-Latn"), Lexicon(own))
        assertEquals("No hurry", words.text(P65Words.SLOW))
        assertEquals("Padh ke dekho", words.text(P65Words.TEXT))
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
                    "does not begin with ${phase.prefix}".takeUnless { key.startsWith(phase.prefix) },
                    "defined twice".takeUnless { seen.add(key) },
                ).plus(line.faults()).map { "$key: $it" }
            }
        }
    }

    private fun Line.faults(): List<String> {
        val forms = listOf(hinglish, hindi, english)
        val slots = forms.map { form -> slot.findAll(form).map { it.value }.toSet() }
        val letters = slot.replace(hindi, "").any(Char::isLetter)
        return listOfNotNull(
            "a form is blank".takeIf { forms.any(String::isBlank) },
            "the placeholders differ".takeIf { slots.distinct() != listOf(slots.first()) },
            "the Hindi form is not in Devanagari".takeIf { letters && !devanagari.containsMatchIn(hindi) },
            "the Hinglish or English form is in Devanagari".takeIf { devanagari.containsMatchIn(hinglish + english) },
        )
    }

    private companion object {
        const val FIRST = 51
        const val LAST = 75
    }
}
