package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.model.ir.Target
import studio.script.model.story.LaneId
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A fact comes in the first episode in which the player can hold its paper and the phone can read it, and in no other. */
internal class BookPapersTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun aPaperSpeaksWhereItIsBoundAndOpen() {
        val message = "{ episode = 2, anchor = 'message(nell, 23:40, \"The camera\")' }"
        val gates =
            listOf(
                Triple(ONE, "\"always\"", ONE to null),
                Triple(TWO, "\"always\"", TWO to null),
                Triple(ONE, "\"P01\"", ONE to CLUE_LINE),
                Triple(TWO, "\"P01\"", TWO to null),
                Triple(TWO, "\"P02\"", TWO to CLUE_LINE),
                Triple(TWO, message, TWO to MESSAGE_LINE),
            )
        for ((bound, gate, expected) in gates) {
            for (source in listOf(ROW, LINE)) {
                val title = title(bound, gate)
                val book = title.book(source)
                val home =
                    book.facts
                        .single()
                        .found.home
                assertEquals(expected, home.origin.episode to home.line?.line, "$bound $gate")
                val speaking = listOf(ONE, TWO).filter { book.table(title.episode(it)) != null }
                assertEquals(listOf(expected.first), speaking, "$bound $gate")
            }
        }
    }

    @Test
    fun aPaperThatOpensAfterItsEpisodeIsRefusedWithAWayOut() {
        val message = "{ episode = 2, anchor = 'message(nell, 23:40, \"The camera\")' }"
        for (gate in listOf("\"P02\"", message)) {
            for (source in listOf(ROW, LINE)) {
                val (said, line) = title(ONE, gate).refused(source)
                assertContains(said, "is bound in episode 1 and opens in episode 2")
                assertContains(said, "Stand the fact on the clue that opens it, or bind the paper in episode 2")
                assertContains(line, "source = ")
            }
        }
    }

    @Test
    fun aMessageIsTheOneThatIsMeant() {
        val title = title(ONE, "\"always\"")
        assertContains(title.refused(fact("message(nell, 21:00, \"The desk\")")).first, "More than one line")
        assertContains(title.refused(fact("message(nell, 21:10, \"I am here\")")).first, "More than one line")
        val book = title.book(fact("message(nell, 21:20, \"Good night\")"))
        assertEquals(
            LaneId("nell"),
            book.facts
                .single()
                .fact.lane,
        )
        assertContains(title.refused(fact("line(note, 2)", "who = \"kit\"")).first, "Line 2 of note is empty")
    }

    /** Only the names that this episode uses: another name of the same spot would tell where the story goes. */
    @Test
    fun aSecondNameOfAPlaceStaysOutOfThePackThatDoesNotUseIt() {
        val title = title(ONE, "\"always\"")
        val late = fact("pin(P02)", "who = \"kit\"\nplace = \"Harbour\"\nat = \"28 Feb 2028 · 23:30\"")
        val far = fact("pin(P01)", "who = \"kit\"\nplace = \"Old Mill\"\nat = \"28 Feb 2028 · 21:07\"")
        val here = fact("message(nell, 21:20, \"Good night\")", "place = \"West Library\"")
        val hall = fact("message(nell, 23:40, \"The camera\")", "place = \"Hall\"")
        val doors = road("Hall", "Harbour", ZERO) + road("West Library", "Hall", ZERO)
        val roads = road("West Library", "Old Mill", TWELVE + ONE) + road("Harbour", "Old Mill", TWELVE)
        val book = title.book(doors + roads + here + far + late + hall)
        val ways = listOf(ONE, TWO).map { assertNotNull(book.table(title.episode(it))).ways }
        assertEquals(listOf("west-library old-mill 12"), ways.first().map { "${it.from} ${it.to} ${it.minutes}" })
        assertEquals(
            listOf("hall harbour 0", "harbour old-mill 12", "hall old-mill 13"),
            ways.last().map {
                "${it.from} ${it.to} ${it.minutes}"
            },
        )
    }

    @Test
    fun namesOfOneSpotAreJoinedThroughANameNobodyUses() {
        val title = title(ONE, "\"always\"")
        val here = fact("message(nell, 21:20, \"Good night\")", "place = \"West Library\"")
        val there = fact("message(nell, 21:00, \"The desk is\")", "place = \"Attic\"")
        val later =
            fact("pin(P02)", "who = \"kit\"\nplace = \"Stair\"\nat = \"28 Feb 2028 · 23:30\"") +
                fact("message(nell, 23:40, \"The camera\")", "place = \"Hall\"")
        val doors = road("Attic", "Stair", ZERO) + road("Stair", "Hall", ZERO) + road("West Library", "Hall", ZERO)
        val (way) = assertNotNull(title.book(doors + here + there + later).table(title.episode(ONE))).ways
        assertEquals(setOf("west-library", "attic") to ZERO, setOf(way.from.value, way.to.value) to way.minutes)
    }

    private fun road(
        from: String,
        to: String,
        minutes: Int,
    ) = "[[road]]\nfrom = \"$from\"\nto = \"$to\"\nminutes = $minutes\n"

    private fun title(
        bound: Int,
        gate: String,
    ) = SmallTitle(
        temp.newFolder().toPath(),
        listOf(FIRST, SECOND),
        listOf(ONE, TWO).map { if (it == bound) BIND else "" },
        FILES.replace("GATE", gate),
    )

    companion object {
        private const val ZERO = 0
        private const val ONE = 1
        private const val TWO = 2
        private const val TWELVE = 12
        private const val CLUE_LINE = 4
        private const val MESSAGE_LINE = 3
        private val ROW = fact("row(register, 1)", "who = \"kit\"")
        private val LINE = fact("line(note, 1)", "who = \"kit\"\nat = \"21:15\"")

        fun fact(
            source: String,
            more: String = "",
        ) = "[[fact]]\nsource = '$source'\n$more\n"

        const val FIRST = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 20:00 · You are at West Library · the lamps go out
            @ Nell
            + P01 | Gate picture | The picture shows 21.07.
            21:00 Nell: The desk is closed.
            21:00 Nell: The desk was cold.
            21:10 Nell: I am here.
            21:20 Nell: Good night.
            @ GROUP · Night Desk
            21:21 Nell: Good night, all of you.
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val SECOND = """
            = EP 2 | The same evening | 28 Feb 2028 | Somebody counts the returns again and finds one missing.
            @ Nell
            23:40 Nell: The camera was slow by three.
            + P02 | Tram ticket | Stamped at 23.30.
            21:10 Nell: I am here.
            ! 23:59 · Catalogue · Nothing is due.
        """
        const val BIND = """
            [[log]]
            id = "gate-log"
            rows = [{ time = "20:50", text = "In" }, { time = "0:05", text = "Out" }]
            [[doc]]
            id = "note-page"
            template = "typewritten"
            pages = ["Closing list\n\nThe last lamp"]
        """
        const val FILES = """
            [[folder]]
            id = "papers"
            name = "Papers"
            [[file]]
            id = "register"
            folder = "papers"
            name = "Register"
            kind = "log"
            date = "28 Feb 2028"
            log = "gate-log"
            visibleFrom = GATE
            [[file]]
            id = "note"
            folder = "papers"
            name = "Note"
            kind = "document"
            date = "28 Feb 2028"
            doc = "note-page"
            visibleFrom = GATE
        """
    }
}
