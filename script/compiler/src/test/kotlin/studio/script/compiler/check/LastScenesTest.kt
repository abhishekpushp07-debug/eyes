package studio.script.compiler.check

import org.junit.Test
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.shown
import studio.script.compiler.report.EndingReport
import kotlin.test.assertEquals

internal class LastScenesTest {
    @Test
    fun thePageShowsHowEachEndLooks() {
        val title = WrittenTitle("p73")
        assertEquals(PAGE, EndingReport(title.source, listOf(title.season())).page())
    }

    @Test
    fun anEndIsMoreThanAName() {
        val found =
            bad.mapValues { (_, change) ->
                WrittenTitle("p73").change(LAST_EVENING, *change.toTypedArray()).faults()
            }
        assertEquals(expected, found.mapValues { (_, faults) -> faults.joinToString("\n") })
    }

    /** What every road shows belongs to no end, and neither does what two ends share. */
    @Test
    fun aSceneForTwoEndsBelongsToNone() {
        val shared = WrittenTitle("p73").change(LAST_EVENING, "% IF WROTE-KEPT " to "% IF WROTE ")
        val page = EndingReport(shared.source, listOf(shared.season())).page()
        assertEquals(PAGE.lines().filterNot { "lodd" in it }, page.lines())
    }

    /** A paper that is asked for can be missing from his hand, even where every paper is taken. */
    @Test
    fun aProofIsNoLastScene() {
        val asked = "$WAITS\n? What was in it?\n- [pin P01] The letter => Yes.\n- [pin P02 x] The offer => Yes."
        val title =
            WrittenTitle("p73")
                .change(LAST_EVENING, WAITS to asked)
                .write(LAST_BINDING, "[[choice]]\nat = \"What was in it\"\nresolve = \"commit\"\n")
        assertEquals(listOf(expected.getValue("he could fail")), title.faults())
    }

    /** One time to find, and none is marked as wrong. Every other time that he sets is a miss all the same. */
    @Test
    fun aToolIsNoLastScene() {
        val clock = "tool = \"clock\"\n[[choice.option]]\nat = \"23.40\"\ntargets = [\"time(23:40,23:40)\"]\n"
        val title = asked("- [ok] 23.40 => You heard it go.", clock)
        assertEquals(listOf(expected.getValue("he could fail")), title.faults())
        val kept = asked("- [ok] 23.40 => You heard it go.", "resolve = \"optional\"\n$clock")
        assertEquals(title.faults(), kept.faults())
    }

    /** On the page of his devices every touch is one of the options. */
    @Test
    fun aToolInWhichNothingIsWrongMayStandThere() {
        val options = "- [ok] Shut the old phone => It goes dark.\n- [ok] Leave it => It glows."
        val title = asked(options, "tool = \"devices\"\n")
        assertEquals(emptyList(), title.faults())
    }

    /** The list of the tools in which nobody can miss anything. Every other one asks him to find something. */
    @Test
    fun onlyToolsInWhichEveryTouchIsAnOptionMayStandThere() {
        val options = "- [ok] The first => So be it.\n- [ok] The second => So be it."
        val open = listOf("devices", "field", "objection", "plea", "channel", "envelope")
        val searches =
            "bench case chain clock compare cross exhibit film leak night place search timeline unlock".split(' ')
        val traps =
            (open + searches).filter { tool ->
                asked(options, "tool = \"$tool\"\n").faults().any { "He can get this wrong" in it }
            }
        assertEquals(searches, traps)
    }

    /** He may leave it lying: then he has only looked. */
    @Test
    fun whatHeNeedNotSayIsNoTrap() {
        val options = "- [ok] In your pocket => So it was.\n- [ok] On the seat => So it was."
        val asked = "$WAITS\n? Where was it?\n$options"
        val title =
            WrittenTitle("p73")
                .change(LAST_EVENING, WAITS to asked)
                .write(LAST_BINDING, "[[choice]]\nat = \"Where was it\"\nresolve = \"optional\"\n")
        assertEquals(emptyList(), title.faults())
    }

    private fun asked(
        options: String,
        binding: String,
    ) = WrittenTitle("p73")
        .change(LAST_EVENING, WAITS to "$WAITS\n? What is left of it?\n$options")
        .write(LAST_BINDING, "[[choice]]\nat = \"What is left\"\npresent = \"tool\"\n$binding")

    /** It may be meant like this, so nothing stops for it. */
    @Test
    fun theSameLastWordsAreOnlyAWarning() {
        val title = WrittenTitle("p73").change(LAST_EVENING, *bad.getValue("the same words twice").toTypedArray())
        val found = title.season().problems.single { "close with the same words" in it.message }
        assertEquals(Severity.WARNING, found.severity)
    }

    /** Both came to him only when he took the bus. Fenn's scene stands on that road alone, Lodd's on the other one too. */
    @Test
    fun whatHeMayNeverHaveFoundIsNamedWithTheRoad() {
        val title =
            busOnly().change(
                LAST_EVENING,
                WAITS to "23:44 Fenn: You had the late ticket in your pocket, and the timetable of the last night.",
                MUSEUM to "It hangs in the museum with the timetable of the last night. The late ticket was not there.",
            )
        val said = "e4.story:19 The last scene of \"In a museum\" speaks of"
        assertEquals(
            listOf("$said \"The late ticket\", $MISSED", "$said \"the timetable of the last night\", $MISSED"),
            title.faults(),
        )
        assertEquals(
            setOf(Severity.WARNING),
            title
                .season()
                .missed()
                .map { it.severity }
                .toSet(),
        )
    }

    /** The same words, and the same two things on every road: then nobody can have missed them. */
    @Test
    fun whatEveryRoadGaveHimMayBeNamed() {
        val title =
            WrittenTitle("p73")
                .change("seasons/s1/e3.story", "! 21:15" to "$GIFTS! 21:15")
                .change(LAST_EVENING, MUSEUM to "The late ticket hangs beside the timetable of the last night.")
        assertEquals(emptyList(), title.faults())
    }

    /** A thing in a room is silent until he has what it opens. In a last scene nothing comes after that silence. */
    @Test
    fun aThingThatOpensNothingIsAFault() {
        val room = "[[place]]\npin = \"P04\"\nid = \"garage\"\nlabel = \"The garage\"\n"
        val things = "names = [{ id = \"board\", label = \"Board\", opens = \"pin(P03)\" }]\n"
        val title =
            busOnly()
                .change(LAST_EVENING, MUSEUM to "$MUSEUM\n+ P04 | The garage | Here it stands.")
                .write(LAST_BINDING, room + things)
        val found = title.season().missed().single()
        val said = "In the last scene of \"In a museum\" a touch on \"Board\" opens pin(P03)"
        assertEquals("e4.story:20 $said, $MISSED" to Severity.ERROR, found.shown() to found.severity)
    }

    private fun CheckedSeason.missed() = problems.filter { "may never have found" in it.message }

    /** On the third evening whoever takes the bus gets a pin and a paper. */
    private fun busOnly(): WrittenTitle =
        WrittenTitle("p73")
            .change("seasons/s1/e3.story", "! 21:15" to "% IF BUS | He takes the bus\n$GIFTS% END\n! 21:15")

    private companion object {
        const val LAST_BINDING = "seasons/s1/e4.bind.toml"
        const val LAST_EVENING = "seasons/s1/e4.story"
        const val WAITS = "23:44 Fenn: You had it in your pocket all the time."
        const val GIFTS =
            "+ P03 | The late ticket | Stop four, 23.40.\n" +
                "@ Files\n* 21:14 · Brae sent a document · the timetable of the last night\n"
        const val BOARD = "For example: e1 line 9 > Say: \"Put it back on the board.\", then e2 line 9 > Say:"
        const val MUSEUM = "My mother says they will keep the bus. In a museum, with your letter beside it."
        const val MISSED =
            "and he may never have found it. $BOARD \"I will write to them.\", then e3 line 6 > Take the car"
        val PAGE =
            """
            # How it ends · The Last Bus

            **names** "Six names" · 2 of 8 kinds of road
            - e4 line 9 · scene · 2 rows · you read the names twice

            **seat** "The seat behind the driver" · 1 of 8 kinds of road
            - e4 line 14 · fenn · 2 rows · You had it in your pocket all the time.

            **museum** "In a museum" · 2 of 8 kinds of road
            - e4 line 19 · lodd · 1 row · $MUSEUM

            **stop** "Two minutes at stop four" · 3 of 8 kinds of road
            - e4 line 23 · fenn · 1 row · I waited two minutes. I thought you might still
            - e4 line 27 · fenn · 1 row · I waited two minutes, and you were the only one. I thought the others might still
            - e4 line 31 · fenn · 1 row · I waited two minutes. I thought you might still

            """.trimIndent()
        val bad =
            mapOf(
                "only a name" to
                    listOf(
                        "% IF WROTE-KEPT | He wrote without the letter\n@ Lodd\n23:44 Lodd: $MUSEUM\n% END\n" to "",
                    ),
                "one of its roads shows nothing" to listOf("% IF -KEPT-WROTE-BUS " to "% IF KEPT-WROTE-BUS "),
                "he could fail" to
                    listOf(
                        WAITS to "$WAITS\n? What was in the pocket?\n- [ok] The letter => Yes.\n- [x] A ticket => No.",
                    ),
                "the same words twice" to
                    listOf(
                        WAITS to "23:44 Fenn: I waited two minutes. I thought you might still",
                    ),
            )
        val expected =
            mapOf(
                "only a name" to
                    "endings.toml:17 \"In a museum\" is only a name here: the last evening shows nothing of its own. " +
                    "$BOARD \"I will write to them.\", then e3 line 6 > Take the last bus",
                "one of its roads shows nothing" to
                    "endings.toml:22 \"Two minutes at stop four\" is only a name here: the last evening " +
                    "shows nothing of its own. $BOARD \"I have to think.\", then e3 line 6 > Take the car",
                "he could fail" to
                    "e4.story:16 He can get this wrong, and it is the last scene of \"The seat behind the driver\". " +
                    "Let him only look, or say one thing",
                "the same words twice" to
                    "e4.story:31 \"The seat behind the driver\" and \"Two minutes at stop four\" " +
                    "close with the same words",
            )
    }
}
