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
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Every slip is planted once, beside the lines that look like one and are right. */
@Suppress("MagicNumber")
internal class ContinuityTest {
    @Test
    fun aNameInTwoSpellingsIsFoundInTheOtherEpisode() {
        val fair = listOf("10:05 Marlow: Marlow's coat. The Marlows are out.")
        assertEquals(listOf(NAME to 6), find(fair, listOf(FIRST, "10:05 ME: Marlov has the key.")))
        assertEquals(emptyList(), find(fair))
        // The month is nobody's name, and neither is a word that the story also writes small.
        val marsh = "10:05 ME: Is Marsh in? Ask Marsh. No, Marsh left in March."
        assertEquals(emptyList(), find(listOf(marsh, "10:06 Marlow: Harsh! That is a harsh word.")))
        assertEquals(listOf(NAME to 6), find(listOf(marsh, "10:06 Marlow: Is it Marth?")))
        // A short name is close to many words, so it has to stand inside a sentence.
        assertEquals(listOf(NAME to 5), find(listOf("10:05 ME: Is Neda in?")))
        assertEquals(emptyList(), find(listOf("10:05 ME: Nera is a river. Is Vera in? Is it Neras?")))
        val often = listOf("10:05 ME: Did Petra ring?", "10:06 Marlow: No, Petra left. Ask Petra.")
        assertEquals(listOf(NAME to 7), find(often + "10:07 ME: I saw Petre today."))
        // Said as often as the other one, it is somebody else.
        val other = List(3) { "10:0${it + 7} ME: I saw Petre today." }
        assertEquals(emptyList(), find(often + other))
    }

    /** One spelling is one finding, however often he writes it. A short word is close to every short name. */
    @Test
    fun aSpellingIsNamedOnceAndAnAliasIsANameToo() {
        assertEquals(
            listOf(NAME to 5),
            find(listOf("10:05 ME: Is Marlov in?", "10:06 ME: Ask Marlov.")),
        )
        assertEquals(listOf(NAME to 5), find(listOf("10:05 ME: Is Marli in?")))
        assertEquals(emptyList(), find(listOf("10:05 ME: Is Marly in? Is it Ner?")))
        val call = "* Missed voice call · Marlow · 10.14"
        assertEquals(listOf(DATE to 6), find(listOf(call, "10:50 ME: Marly rang at 10:40.")))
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

    /** The player reads all of these, so a wrong day is wrong in each. */
    @Test
    fun aWeekdayIsReadWhereverThePlayerReads() {
        val day = "Monday, 3 January 2030"
        for (line in listOf("+ P01 | Slip | $day.", "+ P01 | $day | A slip.", "! 10:05 · Marlow · $day")) {
            assertEquals(listOf(DATE to 5), find(listOf(line)), line)
        }
        assertEquals(listOf(DATE to 6), find(listOf("? Which day?", "- [ok] That one => $day.", "- [x] No => No.")))
        assertEquals(listOf(DATE to 5), find(listOf("? Is it $day?", "- [ok] That one => Yes.", "- [x] No => No.")))
        // Two wrong days in one line are two findings, and a number that is no day is none.
        assertEquals(listOf(DATE to 5, DATE to 5), find(listOf("10:05 ME: Mon 3 Jan or Fri 5 Jan?")))
        assertEquals(emptyList(), find(listOf("10:05 ME: Is Monday 30 February a day?")))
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
        // Two in the same minute name one time.
        assertEquals(listOf(DATE to 7), find(listOf(call, call, "10:50 Marlow: I called you at 10.40.")))
        // Ten in the evening is ten by the clock on the wall, a minute more or less.
        val early = "* Missed voice call · Marlow · 10.01"
        assertEquals(emptyList(), find(listOf(early, "10:50 Marlow: I called you at 22.00.")))
        // What he wrote the day before speaks of a call of that day, and the one of today is no witness against him.
        assertEquals(emptyList(), find(listOf(call, "31 Dec 2029 Marlow: I called you at 10.40.")))
    }

    @Test
    fun anOwnerWhoWritesOnAPhoneThatAGuestHasIsFound() {
        fun lent(vararg lines: String) =
            find(listOf("# PHONE: Marlow, from 10:04") + lines, first = NERA, phones = PHONES)
        assertEquals(listOf(HELD to 8), lent("@ Marlow", "10:05 Nera: I am on my way."))
        // The minute in which he takes it is his.
        assertEquals(listOf(HELD to 8), lent("@ Marlow", "10:04 Nera: I am on my way."))
        assertEquals(emptyList(), lent("@ Marlow", "10:05 ME: I have her phone."))
        assertEquals(emptyList(), lent("@ Marlow", "02 Jan 2029 Nera: I am on my way."))
        // What she sent before he took it is in the block of what happened meanwhile.
        val meanwhile = arrayOf("# AWAY: 10:01 to 10:04", "@ Marlow", "10:02 Nera: I lend it to you.", "# AWAY END")
        assertEquals(emptyList(), lent(*meanwhile))
        // He has given it back, and it is hers to write on.
        val back = arrayOf("# PHONE: Nera, from 10:06", "@ Marlow", "10:07 Nera: Thank you.")
        assertEquals(emptyList(), lent("@ Marlow", "10:05 ME: I have her phone.", *back))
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

    /** Whoever reads a finding goes to both places. Only he knows which of them is right. */
    @Test
    fun everyFindingNamesBothLines() {
        fun other(vararg lines: String) =
            problems(listOf(listOf(NERA) + OPEN + lines), PHONES)
                .single { it.code in CODES }
                .message
                .substringAfterLast('(')
                .substringBefore(')')
        assertEquals("seasons/s1/e1.story:7", other("10:05 ME: Is Marlew in?"))
        assertEquals("cast.toml:10", other("10:05 ME: Is Neraa in?"))
        assertEquals("seasons/s1/e1.story:1", other("10:05 ME: Come on Mon 3 Jan."))
        val call = "* Missed voice call · Marlow · 10.14"
        assertEquals("seasons/s1/e1.story:6", other(call, "10:50 Marlow: I called you at 10.40."))
        assertEquals("seasons/s1/e1.story:6", other("# PHONE: Marlow, from 10:04", "@ Marlow", "10:05 Nera: Hello."))
        val lower = problems(listOf(OPEN + "10:05 ME: Come on Mon 3 Jan."), null, listOf("", " "))
        assertContains(lower.single { it.code in CODES }.message, "seasons/s1/e1.story:3")
    }

    /** [first] stands above the first line of each episode. */
    private fun find(
        vararg episodes: List<String>,
        first: String? = null,
        phones: String? = null,
    ): List<Pair<ProblemCode, Int?>> {
        val opened = episodes.map { listOfNotNull(first) + OPEN + it }
        val found = problems(opened, phones).filter { it.code in CODES }
        assertEquals(emptyList(), found.filter { it.severity != Severity.WARNING })
        return found.map { it.code to it.ref?.line }
    }

    @OptIn(ExperimentalPathApi::class)
    private fun problems(
        episodes: List<List<String>>,
        phones: String?,
        above: List<String> = emptyList(),
    ): List<Problem> {
        val folder = Files.createTempDirectory("continuity")
        try {
            val season = folder.resolve("seasons/s1").createDirectories()
            val list = episodes.indices.map { it + 1 }
            val rows = list.joinToString { """{ id = "e$it", number = $it, file = "e$it.story" }""" }
            folder.resolve("title.toml").writeText(TITLE.replace("EPISODES", rows))
            folder.resolve("cast.toml").writeText(CAST)
            if (phones != null) {
                folder
                    .resolve("book")
                    .createDirectories()
                    .resolve("phones.toml")
                    .writeText(phones)
            }
            for ((number, lines) in list.zip(episodes)) {
                val all =
                    above + "= EP $number | Desk | $number Jan 2030 | A short day at the front desk, made up." + lines +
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
        const val PHONES = "[[phone]]\nid = \"nera\"\nowner = \"nera\"\nguests = [\"marlow\"]\n"
        const val NERA = "# PHONE: Nera, from 09:00"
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
aliases = ["Marly"]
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
