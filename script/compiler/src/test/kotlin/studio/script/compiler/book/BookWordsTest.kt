package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ThreadId
import studio.script.compiler.book.BookPapersTest.Companion.fact
import studio.script.model.ir.Target
import studio.script.model.story.LaneId
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What the words of a fact and of a clock mean, one by one, and which of them cannot stand together. */
internal class BookWordsTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val title by lazy { title("2028") }

    @Test
    fun wordsThatCannotStandTogetherAreToldAtTheirLine() {
        val wrong =
            listOf(
                Triple(
                    CLOCK + CLOCK.replace("name", "log = \"register\"\nname"),
                    "id = \"gate\"",
                    "A clock above is called",
                ),
                Triple(
                    PRINTED + PRINTED.replace("\"gate\"", "\"tower\""),
                    "log = \"register\"",
                    "has a clock already: gate",
                ),
                Triple(CLOCK + CLUE + "clock = \"nobody\"", "clock = \"nobody\"", "Write one of gate"),
                Triple(CLUE + "clock = \"gate\"", "clock = \"gate\"", "This book has no [[clock]]"),
                Triple("$CLOCK$DESK\nclock = \"gate\"", "clock = \"gate\"", "the player's own phone"),
                Triple(CLOCK.replace("fast = 7", "fast = 1000000"), "fast = 1000000", "more than two days"),
                Triple(CLUE.replace("2028", "2082"), "[[fact]]", "28 Feb 2082, and the player finds it on 28 Feb 2028"),
                Triple(CLUE.replace("28 Feb", "25 Feb"), "[[fact]]", "25 Feb 2028, and nothing else"),
                Triple(CLUE + "lasts = 99999", "lasts = 99999", "more than a month"),
                Triple(
                    CLUE + "until = \"24 Mar 2028 · 21:30\"",
                    "[[fact]]",
                    "24 Mar 2028, and the player finds it",
                ),
                Triple(
                    "$DESK\nplace = \"Hall\"\n$HALL$DESK\nplace = \"West Library\"",
                    "source",
                    "Line 1 says something else",
                ),
                Triple("[[lane]]\nid = \"second\"\nname = \"NELL\"", "name = \"NELL\"", "taken already"),
            )
        for ((book, line, words) in wrong) {
            val (said, at) = title.refused(book)
            assertContains(said, words)
            assertContains(at, line)
        }
    }

    @Test
    fun mistakesComeInTheOrderOfTheBook() {
        val book = "$CLUE\nwhere = \"x\"\n${CLOCK.replace("fast = 7", "")}\n[[road]]\nfrom = \"Hall\"\nminutes = 3"
        val lines = title.read(book).problemsOrEmpty().mapNotNull { it.ref?.line }
        assertEquals(lines.sorted(), lines)
        assertEquals(THREE, lines.size)
    }

    /** A slip in a date leaves one thing alone in another year. Two things that stand together are a night long ago. */
    @Test
    fun anOlderNightIsNoSlipOfTheDate() {
        val seen = CLUE.replace("28 Feb 2028", "3 Jan 2014")
        val rang = fact("pin(P02)", "who = \"kit\"\nat = \"4 Jan 2014 · 01:10\"")
        val book = title.book(seen + rang + DESK)
        assertEquals(listOf("3 Jan 2014", "4 Jan 2014", "28 Feb 2028"), book.facts.map { "${it.fact.at.date}" })
        val torn = title.read(seen + rang.replace("2014", "2015")).problemsOrEmpty().map { it.message }
        assertEquals(TWO, torn.count { "nothing else" in it })
        val ahead = title.read((seen + rang).replace("2014", "2041")).problemsOrEmpty().map { it.message }
        assertEquals(TWO, ahead.count { "finds it on 28 Feb 2028" in it })
    }

    /** All its rows are as wrong as the one date in files.toml, so they do not speak for each other. */
    @Test
    fun aPaperOfAnotherYearNeedsAWitnessThatIsNotItself() {
        val old = title("2018")
        val rows = fact("row(register, 1)", "who = \"kit\"") + fact("row(register, 2)", "who = \"kit\"")
        assertContains(old.refused(rows).first, "Correct its date")
        val ticket = CLUE.replace("28 Feb 2028", "1 Mar 2018")
        assertEquals(THREE, old.book(rows + ticket).facts.size)
    }

    /** Two days are measured from the middle of the evening, and from both ends of a long stay. */
    @Test
    fun nobodyIsHisOwnWitnessAndALongStayIsNearAtBothEnds() {
        val seen = CLUE.replace("28 Feb 2028", "3 Jan 2014")
        val twice = seen + CLUE.replace("28 Feb 2028", "4 Jan 2014")
        assertEquals(TWO, title.read(twice).problemsOrEmpty().count { "nothing else" in it.message })
        val slip = fact("line(note, 3)", "who = \"kit\"\nat = \"28 Feb 2018 · 21:07\"")
        for (good in listOf(LINE + slip, CLUE + seen)) assertContains(title.refused(good).first, "nothing else")
        val stay = CLUE.replace("28 Feb 2028", "1 Feb 2018") + "lasts = 44640\n"
        val after = fact("pin(P02)", "who = \"kit\"\nat = \"5 Mar 2018 · 01:10\"")
        for (book in listOf(stay + after, after + stay)) assertEquals(TWO, title.book(book).facts.size)
        assertEquals(ONE, title.book(CLUE.replace("28 Feb 2028 · 21:07", "26 Feb 2028 · 12:00")).facts.size)
        val early = title.refused(CLUE.replace("28 Feb 2028 · 21:07", "26 Feb 2028 · 11:59"))
        assertContains(early.first, "within two days")
    }

    @Test
    fun aFactMayNameItsPersonItsDayAndItsEnd() {
        val line = fact("line(note, 1)", "who = \"kit\"\nat = \"29 Feb 2028 · 00:15\"\nuntil = \"1 Mar 2028 · 00:30\"")
        val said = title.book(line + DESK.replace("\n\n", "\nwho = \"kit\"\n")).facts.map { it.fact }
        assertEquals("29 Feb 2028 00:15 for 1455", said.first().let { "${it.at.date} ${it.at.clock} for ${it.lasts}" })
        assertEquals(LaneId("kit"), said.last().lane)
    }

    @Test
    fun aClockOfAPaperPrintsItsTimes() {
        val book = title.book(CLOCK.replace("fast = 7", "fast = 7\ndoc = \"note\"") + LINE)
        assertEquals(
            "gate",
            book.facts
                .single()
                .fact.clock,
        )
        assertEquals(
            "21:08",
            book
                .truth(book.facts.single().fact)
                .at.clock
                .toString(),
        )
    }

    /** The same fact written twice is one, and a clock that prints nothing here is not worth a word in the pack. */
    @Test
    fun aPackHoldsEachFactOnceAndNoClockWithoutOne() {
        val table = assertNotNull(title.book(CLOCK + LINE + LINE).table(title.episode(ONE)))
        assertEquals(ONE, table.facts.size)
        assertEquals(emptyList(), table.clocks)
        val later =
            title.book(DESK + DESK.replace("21:20, \"Good night\"", "21:21, \"Good night\"").replace("nell", "desk"))
        assertEquals(TWO, later.facts.size)
    }

    /** The search of the phone drops vowel signs, and then these two are one word. */
    @Test
    fun aFactOnOneWordNeverLandsOnAWordWithOtherVowelSigns() {
        fun evening(other: String) =
            SmallTitle(
                temp.newFolder().toPath(),
                listOf("$HEAD\n@ Nell\n21:00 Nell: $FATHER\n$other\n21:05 Kit: $HUSBAND\n$TAIL"),
            )
        val father = fact("message(nell, 21:00, \"$FATHER\")")
        val apart = evening("@ Kit").book(father + fact("message(kit, 21:05, \"$HUSBAND\")"))
        val sources =
            listOf("nell" to FATHER, "kit" to HUSBAND).map { (at, words) ->
                Target.Message(ThreadId(at), words)
            }
        assertEquals(sources, apart.facts.map { it.fact.source })
        val missing = evening("@ Kit").refused(fact("message(kit, 21:05, \"$FATHER\")"))
        assertContains(missing.first, "No line of the script begins so")
        assertContains(evening("").refused(father).first, "reads the same to the phone and could be taken for it")
    }

    private fun title(year: String): SmallTitle {
        val scripts = listOf(BookPapersTest.FIRST, BookPapersTest.SECOND)
        val files = BookPapersTest.FILES.replace("GATE", "\"always\"").replace("28 Feb 2028", "28 Feb $year")
        return SmallTitle(temp.newFolder().toPath(), scripts, listOf(BookPapersTest.BIND), files)
    }

    private companion object {
        const val FATHER = "पिता आए"
        const val HUSBAND = "पति आए"
        const val HEAD =
            "= EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.\n" +
                "* 20:00 · You are at West Library · the lamps go out"
        const val TAIL = "! 23:20 · Catalogue · Nothing is due."
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val CLOCK = """[[clock]]
id = "gate"
name = "Gate register"
fast = 7
learned = 'message(nell, 21:20, "Good night")'
"""
        val PRINTED = CLOCK.replace("fast = 7", "fast = 7\nlog = \"register\"")
        val CLUE = fact("pin(P01)", "who = \"kit\"\nat = \"28 Feb 2028 · 21:07\"")
        val LINE = fact("line(note, 1)", "who = \"kit\"\nat = \"21:15\"")
        val DESK = fact("message(nell, 21:20, \"Good night\")")
        const val HALL = "[[road]]\nfrom = \"Hall\"\nto = \"West Library\"\nminutes = 1\n"
    }
}
