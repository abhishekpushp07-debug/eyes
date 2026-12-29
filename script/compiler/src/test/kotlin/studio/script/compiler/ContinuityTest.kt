package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import java.nio.file.Files
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Every slip is planted once, beside the lines that look like one and are right. */
@Suppress("MagicNumber")
internal class ContinuityTest {
    @Test
    fun aNameInTwoSpellingsIsFoundInTheOtherEpisode() {
        val fair = listOf("10:05 Marlow: Marlow's coat. The Marlows are out. A mellow day, Mellow.")
        assertEquals(listOf(NAME to 6), find(fair, listOf(FIRST, "10:05 ME: Marlov has the key.")))
        assertEquals(emptyList(), find(fair))
        // A short name is close to many words, so it has to stand inside a sentence.
        assertEquals(listOf(NAME to 5), find(listOf("10:05 ME: Is Neda in?")))
        assertEquals(emptyList(), find(listOf("10:05 ME: Nera is a river. Is Vera in? Is it Neras?")))
        val often = listOf("10:05 ME: Did Petra ring?", "10:06 Marlow: No, Petra left. Ask Petra.")
        assertEquals(listOf(NAME to 7), find(often + "10:07 ME: I saw Petre today."))
        // Said as often as the other one, it is somebody else.
        val other = List(3) { "10:0${it + 7} ME: I saw Petre today." }
        assertEquals(emptyList(), find(often + other))
    }

    /** Without its marks this name would be the same word twice, so nothing would be found. */
    @Test
    fun aMarkOfAnotherAlphabetCountsAsALetter() {
        assertEquals(listOf(NAME to 5), find(listOf("10:05 ME: कल सुनिता आई थी।")))
        assertEquals(emptyList(), find(listOf("10:05 ME: कल सुनीता आई थी।")))
    }

    @Test
    fun aWeekdayThatIsNotThatDateIsFound() {
        val wrong =
            listOf(
                "Come on Monday, 3 January 2030.",
                "Come on Mon 3 Jan.",
                "Come on Friday the 3rd of January.",
                "Come on Friday, January 3rd, 2030.",
                "It was 31 December (Sunday).",
            )
        for (words in wrong) assertEquals(listOf(DATE to 5), find(listOf("10:05 Marlow: $words")), words)
        val right =
            listOf(
                "Come on Thursday, 3 January 2030.",
                "Come on Thurs 3 Jan.",
                "He sat 3 January out.",
                "It was 31 December (Monday).",
                "It was Tuesday, 3 January 2023.",
                "Come on Monday. 3 January is too late.",
            )
        for (words in right) assertEquals(emptyList(), find(listOf("10:05 Marlow: $words")), words)
    }

    @Test
    fun aTimeToldAboutACallThatItsOwnLineContradictsIsFound() {
        val call = "* Missed voice call · Marlow · 10.14"
        for (words in listOf("Marlow: I called you at 10.40.", "ME: Marlow rang at 10:40. I slept.")) {
            assertEquals(listOf(DATE to 6), find(listOf(call, "10:50 $words")), words)
        }
        val right =
            listOf(
                "Marlow: I called you at 10.14.",
                "Marlow: I called you at 10.15.",
                "Marlow: I will call you at 10.40.",
                "Marlow: Your call at 10.40 woke me.",
                "ME: I called Marlow at 10.40.",
            )
        for (words in right) assertEquals(emptyList(), find(listOf(call, "10:50 $words")), words)
        // Two of them ask nobody which one he means.
        val twice = listOf(call, "* Missed voice call · Marlow · 10.20", "10:50 Marlow: I called you at 10.40.")
        assertEquals(emptyList(), find(twice))
    }

    @Test
    fun whoeverWritesWithoutHisPhoneIsFound() {
        val held = listOf("# PHONE: Marlow, from 10:04", "10:05 Marlow: I am on my way.")
        assertEquals(listOf(HELD to 6), find(held))
        assertEquals(emptyList(), find(listOf("# PHONE: Marlow, from 10:06", held.last())))
        assertEquals(emptyList(), find(listOf("# PHONE: Nera, from 10:04", held.last())))
        val away = listOf("# AWAY: 10:02 to 10:20", "10:05 ME: Here.", "10:06 Marlow: Hello?", "# AWAY END")
        assertEquals(listOf(HELD to 6), find(away + "10:21 ME: Back."))
    }

    @Test
    fun aLineThatIsMarkedAsMeantIsLeftAlone() {
        val slip = "10:05 Marlow: Come on Monday, 3 January 2030."
        assertEquals(emptyList(), find(listOf("# MEANT: the caller has the wrong day", slip)))
        val question = listOf("? Which day?", "- [ok] Monday, 3 January 2030 => Right.", "- [x] Another => No.")
        assertEquals(listOf(DATE to 6), find(question))
        assertEquals(emptyList(), find(listOf("# MEANT: nobody has a calendar") + question))
        // The next line is not covered.
        assertEquals(listOf(DATE to 7), find(listOf("# MEANT: once", slip, slip.replace("05", "06"))))
    }

    @Test
    fun noTitleInTheTreeContradictsItself() {
        for (title in listOf("tareekh", "_fixtures/mini", "demo-two", "_fixtures/big")) {
            val source = storySource(title)
            val found =
                source.manifest.seasons
                    .flatMap { checkSeason(source, it).problems }
                    .filter { it.code in CODES }
            assertEquals(emptyList(), found, title)
        }
    }

    private fun find(vararg episodes: List<String>): List<Pair<ProblemCode, Int?>> {
        val found = problems(episodes.toList()).filter { it.code in CODES }
        assertEquals(emptyList(), found.filter { it.severity != Severity.WARNING })
        return found.map { it.code to it.ref?.line }
    }

    @OptIn(ExperimentalPathApi::class)
    private fun problems(episodes: List<List<String>>): List<Problem> {
        val folder = Files.createTempDirectory("continuity")
        try {
            val season = folder.resolve("seasons/s1").createDirectories()
            val list = episodes.indices.map { it + 1 }
            val rows = list.joinToString { """{ id = "e$it", number = $it, file = "e$it.story" }""" }
            folder.resolve("title.toml").writeText(TITLE.replace("EPISODES", rows))
            folder.resolve("cast.toml").writeText(CAST)
            for ((number, lines) in list.zip(episodes)) {
                val all =
                    listOf("= EP $number | Desk | $number Jan 2030 | A short day at the front desk, made up.") + OPEN +
                        lines +
                        END
                season.resolve("e$number.story").writeText(all.joinToString("\n", postfix = "\n"))
            }
            val source = assertNotNull(ManifestReader.read(folder).getOrNull())
            val problems = checkSeason(source, source.manifest.seasons.single()).problems
            assertEquals(emptyList(), problems.filter { it.severity == Severity.ERROR })
            return problems
        } finally {
            folder.deleteRecursively()
        }
    }

    private companion object {
        val NAME = ProblemCode.STORY_NAME_CLASH
        val DATE = ProblemCode.STORY_DATE_CLASH
        val HELD = ProblemCode.STORY_PHONE_NOT_HELD
        val CODES = setOf(NAME, DATE, HELD)
        const val FIRST = "10:04 ME: Morning."
        val OPEN = listOf("@ Marlow", "10:00 Marlow: Hello.", "10:01 ME: Hello.")
        const val END = "! 23:00 · Marlow · See you tomorrow"
        const val TITLE = """id = "desk"
name = "Desk"
version = 1
engineApi = 1
[[seasons]]
id = "s1"
name = "One"
episodes = [EPISODES]
[[apps]]
id = "chat"
kind = "chat"
label = "Chat"
"""
        const val CAST = """[[contacts]]
id = "me"
name = "ME"
kind = "ME"
[[contacts]]
id = "marlow"
name = "Marlow"
kind = "PERSON"
[[contacts]]
id = "nera"
name = "Nera"
kind = "PERSON"
[[contacts]]
id = "sunita"
name = "सुनीता"
kind = "PERSON"
[[threads]]
id = "marlow"
written = "Marlow"
title = "Marlow"
kind = "CHAT"
host = "chat"
members = ["me", "marlow"]
"""
    }
}
