package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.book.AskedEvening.ASK
import studio.script.compiler.book.AskedEvening.DAY
import studio.script.compiler.book.AskedEvening.DESK
import studio.script.compiler.book.AskedEvening.FORK
import studio.script.compiler.book.AskedEvening.KIT
import studio.script.compiler.book.AskedEvening.LEAVES
import studio.script.compiler.book.AskedEvening.MISS
import studio.script.compiler.book.AskedEvening.NIGHT
import studio.script.compiler.book.AskedEvening.asked
import studio.script.compiler.book.AskedEvening.reply
import studio.script.compiler.book.AskedEvening.span
import studio.script.compiler.book.BookPapersTest.Companion.fact
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** What stands on one road and not on another, and what somebody can mark who is wrong. */
internal class AskedRoadsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun bothEndsMayStandInTwoBranchesOfOneRoad() {
        val lines = "$FORK\n${mill(LEAVES)}\n% IF MILL | the yard\n$NIGHT"
        assertEquals(emptyList(), temp.asked(lines, span("21:10", "21:29"), after = "% END"))
    }

    /** It lies in the silence by the true time and not by the printed one, or the other way round. */
    @Test
    fun aClueOfOneRoadFillsTheSilenceByEitherTime() {
        val lines = "20:50 Nell: $FAST\n$LEAVES\n$NIGHT\n$FORK\n${mill(CLUE)}"
        val (told) = temp.asked(lines, span("21:10", "21:29"), book = clock(CLOCKED) + seen("21:33", GATE))
        assertContains(told, "not everybody can find that: pin(P01) of 21:26 fills it.")
        val late = lines.replace("20:50 Nell: $FAST\n", "")
        val book = clock("21:45").replace("fast = 7", "fast = 90") + seen("21:20", GATE)
        val (printed) = temp.asked(late, span("21:10", "21:29"), after = "21:45 Nell: $FAST", book = book)
        assertContains(printed, "not everybody can find that: pin(P01) of 21:20 fills it.")
    }

    @Test
    fun aClockMayBeToldOnOneRoad() {
        val lines = "$FORK\n${mill("20:50 Nell: $FAST")}\n$LEAVES\n$NIGHT\n$CLUE"
        val (told) = temp.asked(lines, span("21:10", "21:29"), book = clock(CLOCKED) + seen("21:33", GATE))
        assertContains(told, "not everybody can find that: pin(P01) of 21:26 fills it.")
        assertContains(told, "> The mill")
    }

    /** Somebody was seen about then, and that may have been in the silence. */
    @Test
    fun aVagueClueOfOneRoadReachesIntoTheSilence() {
        val lines = "$LEAVES\n$NIGHT\n$FORK\n${mill(CLUE)}"
        for (at in listOf("21:06", "21:33")) {
            val book = "shortest = 19\n$DESK" + seen(at, "about = 5\n")
            assertContains(temp.asked(lines, span("21:10", "21:29"), book = book).single(), "only about right")
            assertEquals(emptyList(), temp.asked(lines, span("21:10", "21:29"), book = book.replace("= 5", "= 4")))
        }
    }

    @Test
    fun oneOfTwoTargetsIsEnough() {
        val two = "${span("21:10", "21:29")}', '${span("21:10", "21:28")}"
        assertEquals(emptyList(), temp.asked("$LEAVES\n$NIGHT", two))
    }

    @Test
    fun aPairIsTwoThings() {
        val three = "set(pin(P01), message(nell, 21:29, \"Good\"), message(nell, 21:10, \"I am\"))"
        val road = "[[road]]\nfrom = \"West Library\"\nto = \"Yard\"\nminutes = 12\n"
        val book = DESK + seen("21:27", "place = \"Yard\"\n") + road
        assertEquals(ONE, temp.asked("$LEAVES\n$NIGHT\n$CLUE", three, book = book).size)
        assertEquals(ONE, temp.asked("$LEAVES\n$NIGHT\n$CLUE", span("21:10", "21:27"), three, book = book).size)
    }

    @Test
    fun aWrongAnswerNeedsOneRoadAndAClockThatIsKnownThere() {
        val more = "$LEAVES\n$NIGHT\n$FORK\n${mill("21:40 Nell: One more thing.")}"
        assertEquals(emptyList(), temp.asked(more, span("21:10", "21:29"), span("21:29", "21:40")))
        val book = clock(CLOCKED) + seen("21:27", GATE)
        val turned = "20:50 Nell: $FAST\n$LEAVES\n$NIGHT\n$CLUE"
        assertEquals(emptyList(), temp.asked(turned, span("21:20", "21:29"), span("21:10", "21:20"), book = book))
        val late = turned.replace("20:50 Nell: $FAST\n", "")
        val told = "21:45 Nell: $FAST"
        val bookOfLate = clock("21:45") + seen("21:22", GATE)
        val wrong = temp.asked(late, span("21:10", "21:22"), span("21:15", "21:29"), after = told, book = bookOfLate)
        assertContains(wrong.single(), "pin(P01) of 21:22 fills it")
    }

    /** She says it only to somebody who was wrong, so it holds up no right answer, and a wrong one may stand on it. */
    @Test
    fun whatAWrongAnswerBringsHoldsNothingUp() {
        val lines = "$LEAVES\n$KIT\n$MISS\n$NIGHT\n21:40 Nell: Good night again."
        val retry = reply("retry")
        val (told) = temp.asked(lines, span("21:20", "21:29"), binding = retry)
        assertContains(told, "a message of 21:20 (e1 line 8) comes only after a wrong answer.")
        val right = span("21:29", "21:40")
        assertEquals(emptyList(), temp.asked(lines, right, span("21:10", "21:29"), binding = retry))
        assertEquals(emptyList(), temp.asked(lines, right, span("21:20", "21:29"), binding = retry))
    }

    @Test
    fun whatSheSaysToOneAnswerIsHeardByWhoGaveIt() {
        val lines = "$LEAVES\n$KIT\n$ASK\n$NIGHT"
        val (fills) = temp.asked(lines, span("21:10", "21:29"))
        assertContains(fills, "not everybody can find that: a message of 21:20 (e1 line 8) fills it.")
        assertContains(fills, "For example: e1 line 8 > Where are you?")
        val (ends) = temp.asked(lines, span("21:20", "21:29"))
        assertContains(ends, "a message of 21:20 (e1 line 8) comes only with one answer (e1 line 8).")
        assertContains(ends, "For example: e1 line 8 > Say nothing.")
    }

    @Test
    fun theExampleIsTheShortestRoad() {
        val turn = "? Which way back?\n- [ok] Left => Fine. {LEFT}\n- [ok] Right => Fine. {RIGHT}"
        val second = "% IF HUT | the path\n$turn\n% END"
        val left = "% IF LEFT | the ditch\n21:21 Nell: Over here.\n% END"
        val (told) =
            temp.asked("$LEAVES\n$FORK\n$second\n${mill("21:20 Nell: Wait.")}\n$left\n$NIGHT", span("21:10", "21:29"))
        assertContains(told, "a message of 21:20 (e1 line 14) fills it. For example: e1 line 5 > The mill")
        val both = "${mill("21:20 Nell: Wait.")}\n${mill("21:21 Nell: Wait.").replace("MILL", "HUT")}"
        val (all) = temp.asked("$LEAVES\n$FORK\n$both\n$NIGHT", span("21:10", "21:29"))
        assertContains(all, "nobody can find that")
        assertFalse("For example" in all, all)
    }

    /** Only what is there and stands on her line is named, and nobody needs an example of a road when all are the same. */
    @Test
    fun nothingButTheReasonIsNamed() {
        val lines = "$FORK\n$LEAVES\n$KIT\n21:20 Nell: Wait for me.\n$NIGHT"
        val (told) = temp.asked(lines, span("21:10", "21:29"), after = CLUE, book = DESK + seen("21:25"))
        val asked = "\"Nineteen minutes\" asks for the silence from 21:10 to 21:29 on the line of Nell"
        assertEquals("$asked, and nobody can find that: a message of 21:20 (e1 line 11) fills it.", told)
        val long = seen("21:12", "until = \"21:20\"\n")
        val (stay) = temp.asked("$LEAVES\n$NIGHT\n$CLUE", span("21:10", "21:29"), book = DESK + long)
        assertContains(stay, "pin(P01) of 21:12 to 21:20 fills it.")
    }

    /** The other clue is the first of the book and has nothing to do with it. */
    @Test
    fun withoutANameTheNearestLineIsMeant() {
        val kit = fact("pin(P01)", "who = \"kit\"\nat = \"$DAY · 21:01\"")
        val (told) = temp.asked("$LEAVES\n$NIGHT\n$CLUE", span("21:10", "21:28", ""), book = kit + DESK)
        assertContains(told, "nothing on the line of Nell begins at 21:28.")
        val phone = "[[lane]]\nid = \"red-phone\"\nname = \"The red phone\"\n"
        val rang = fact("pin(P01)", "who = \"red-phone\"\nat = \"$DAY · 21:01\"")
        val (red) =
            temp.asked("$LEAVES\n$NIGHT\n$CLUE", span("21:01", "21:28", ", red-phone"), book = phone + rang + DESK)
        assertContains(red, "nothing on the line of The red phone begins at 21:28.")
    }

    private fun mill(line: String) = "% IF MILL | the lane\n$line\n% END"

    private fun seen(
        at: String,
        more: String = "",
    ) = fact("pin(P01)", "who = \"nell\"\nat = \"$DAY · $at\"\n$more")

    private fun clock(told: String) =
        "[[clock]]\nid = \"gate\"\nname = \"Gate register\"\nfast = 7\nlearned = 'message(nell, $told, \"The gate\")'\n"

    private companion object {
        const val ONE = 1
        const val CLUE = "+ P01 | Tram ticket | Stamped at 21.27."
        const val FAST = "The gate clock runs fast."
        const val CLOCKED = "20:50"
        const val GATE = "clock = \"gate\"\n"
    }
}
