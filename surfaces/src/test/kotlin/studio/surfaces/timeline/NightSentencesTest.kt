package studio.surfaces.timeline

import org.junit.Test
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.Gap
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId
import studio.script.model.words.P67Words
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every sentence of the tool, in the three languages a title can speak. */
class NightSentencesTest {
    @Test
    fun everyLanguageSaysTheSameNight() {
        val said =
            listOf("hi-Latn", "hi", "en").map { language ->
                val talk = NightSentences(Words.of(language))
                "${talk.clock(gate(-FAST))} | ${talk.silence(Gap(fact("20:24"), fact("20:43")), sure = true)}"
            }
        val hours = listOf("from" to "20:24", "to" to "20:43", "length" to "19 minute").toTypedArray()
        val silence = Words.of("hi-Latn").text(P67Words.SILENCE, *hours)
        val expected =
            listOf(
                "Gate register, 7 minute aage | $silence",
                "Gate register, 7 मिनट आगे | 20:24 से 20:43 तक कुछ नहीं, 19 मिनट",
                "Gate register, 7 minutes fast | Nothing from 20:24 to 20:43, 19 minutes",
            )
        assertEquals(expected, said)
    }

    @Test
    fun oneAndManyHaveTheirOwnForm() {
        val lengths = "0 1 59 60 61 125".split(' ').joinToString { english.length(it.toInt()) }
        assertEquals("0 minutes, 1 minute, 59 minutes, 1 hour, 1 hour 1 minute, 2 hours 5 minutes", lengths)
        assertEquals("Gate register, 7 minutes slow", english.clock(gate(FAST)))
        assertEquals("Is the time of the Gate register right?", english.forgotten(gate(FAST)))
    }

    @Test
    fun aTimeIsSaidTwiceOnlyWhenAClockMovedIt() {
        assertEquals("20:31", said("20:31"))
        assertEquals("20:31 on paper, Really 20:24", said("20:31", -FAST))
        assertEquals("20:31 – 20:51 on paper, Really 20:38 – 20:58", said("20:31", FAST, lasts = STAYS))
        assertEquals("00:03 on paper, Really 13 Mar · 23:56", said("00:03", -FAST))
        assertEquals("20:24: desk, and yard too", english.split(fact("20:19"), fact("20:24"), "desk", "yard"))
        assertEquals("14 Mar", english.day(checkNotNull(StoryDate.parse("14 Mar 2028").getOrNull())))
    }

    /** Whoever says "about nine" is never quoted with a bare nine, and what is counted from it is no surer than he was. */
    @Test
    fun whatIsOnlyAboutRightIsSaidSo() {
        assertEquals("about 20:31", said("20:31", about = FAST))
        assertEquals("about 20:31 on paper, Really about 20:24", said("20:31", -FAST, about = FAST))
        assertEquals("about 20:31 – 20:51", said("20:31", lasts = STAYS, about = FAST))
        val (sure, vague) = fact("20:24") to fact("20:43", about = FAST)
        val gap = Gap(sure, vague)
        assertEquals("Nothing from 20:24 to about 20:43, about 19 minutes", english.silence(gap, sure = false))
        val (early, late) = fact("20:24", about = FAST) to fact("20:43")
        assertEquals(
            "Nothing from about 20:24 to 20:43, about 19 minutes",
            english.silence(Gap(early, late), sure = false),
        )
        for ((one, two) in listOf(sure to vague, vague to sure, early to late)) {
            assertEquals("about 20:43: desk, and yard too", english.split(one, two, "desk", "yard"))
        }
        assertEquals("20:43 के आसपास", NightSentences(Words.of("hi")).at(vague))
        val latin = Words.of("hi-Latn")
        assertEquals(latin.text(P67Words.ABOUT, "time" to "20:43"), NightSentences(latin).at(vague))
    }

    /** A word nobody shows is dropped. Those in [waiting] belong to a pocket of this phase that is not built yet. */
    @Test
    fun noWordIsWithoutAPlace() {
        val root =
            generateSequence(
                File("").absoluteFile,
            ) { it.parentFile }.first { it.resolve("settings.gradle.kts").isFile }
        val text =
            listOf("surfaces", "apps", "ui", "app", "engine", "sim", "script")
                .flatMap {
                    root.resolve(it).walkTopDown().filter { file ->
                        file.extension == "kt" &&
                            "/src/main/" in file.path
                    }
                }.joinToString("") { it.readText() }
        val names =
            P67Words::class.java.declaredFields
                .filter { it.type == String::class.java }
                .map { it.name }
        assertTrue(names.size > waiting.size)
        assertEquals(waiting, names.filterNot { Regex("P67Words\\.$it\\b").containsMatchIn(text) }.toSet())
    }
}

private const val FAST = 7
private const val STAYS = 20
private val english = NightSentences(Words.of("en"))
private val waiting =
    "LAY_OUT AS_KEPT PAPER_TITLE PAPER_SILENCE PAPER_SPLIT PAPER_PRINTED".split(' ').toSet()

/** What a slip says of a time that its paper prints on 14 March. */
private fun said(
    clock: String,
    offset: Int = 0,
    lasts: Int = 0,
    about: Int = 0,
): String = english.time(fact(clock, offset, lasts, about)).joinToString()

private fun fact(
    clock: String,
    offset: Int = 0,
    lasts: Int = 0,
    about: Int = 0,
): LaneFact {
    val day = checkNotNull(StoryDate.parse("14 Mar 2028").getOrNull())
    val time = checkNotNull(StoryClock.parse(clock).getOrNull())
    return LaneFact(Target.Text(clock), LaneId("mina"), StoryInstant(day, time), lasts, offset = offset, about = about)
}

private fun gate(offset: Int) = NightDial("gate", "Gate register", offset)
