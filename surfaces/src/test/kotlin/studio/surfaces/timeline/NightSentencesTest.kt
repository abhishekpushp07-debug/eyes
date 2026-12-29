package studio.surfaces.timeline

import org.junit.Test
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.script.model.Words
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
                "${talk.clock(gate(-FAST))} | ${talk.silence(time("20:24"), time("20:43"), SILENT)}"
            }
        val expected =
            listOf(
                "Gate register, 7 minute aage | 20:24 se 20:43 tak kuch nahi, 19 minute",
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
        assertEquals("20:31 on paper, Really 20:24", english.time(time("20:31"), time("20:24")).joinToString())
        assertEquals("20:31 on paper", english.time(time("20:31"), time("20:31")).joinToString())
        assertEquals("20:24: desk, and yard too", english.split(time("20:24"), "desk", "yard"))
        assertEquals("14 Mar", english.day(checkNotNull(StoryDate.parse("14 Mar 2028").getOrNull())))
    }

    /** A word nobody shows is dropped. Those in [waiting] belong to a pocket of this phase that is not built yet. */
    @Test
    fun noWordIsWithoutAPlace() {
        val root =
            generateSequence(
                File("").absoluteFile,
            ) { it.parentFile }.first { it.resolve("settings.gradle.kts").isFile }
        val text =
            listOf("surfaces", "apps", "ui", "app", "engine", "sim")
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
private const val SILENT = 19
private val english = NightSentences(Words.of("en"))
private val waiting =
    listOf(
        "OPEN HOLD KNOT CLOCK_TURN CLOCK_BACK CLOCK_TOLD EMPTY AS_LIST AS_LINE SHOW_THIS CLOSER FURTHER",
        "LAY_OUT AS_KEPT PAPER_TITLE PAPER_SILENCE PAPER_SPLIT PAPER_PRINTED",
    ).flatMap { it.split(' ') }.toSet()

private fun time(clock: String): StoryClock = checkNotNull(StoryClock.parse(clock).getOrNull())

private fun gate(offset: Int) = NightDial("gate", "Gate register", offset)
