package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.book.BookPapersTest.Companion.fact
import studio.script.model.story.LaneId
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What the words of a fact and of a clock mean, one by one, and which of them cannot stand together. */
internal class BookWordsTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val title by lazy {
        val scripts = listOf(BookPapersTest.FIRST, BookPapersTest.SECOND)
        val files = BookPapersTest.FILES.replace("GATE", "\"always\"")
        SmallTitle(temp.root.toPath(), scripts, listOf(BookPapersTest.BIND), files)
    }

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
                Triple(CLUE.replace("2028", "2082"), "at = ", "28 Feb 2082, and its episode plays on 28 Feb 2028"),
                Triple(CLUE.replace("28 Feb", "25 Feb"), "at = ", "25 Feb 2028, and its episode plays on 28 Feb 2028"),
                Triple(CLUE + "lasts = 99999", "at = ", "within two days"),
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
        assertEquals(MANY, lines.size)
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

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val MANY = 3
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
