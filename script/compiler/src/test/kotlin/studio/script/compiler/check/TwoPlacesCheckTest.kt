package studio.script.compiler.check

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.CheckedSeason
import studio.script.compiler.book.CallRecordBookTest
import studio.script.compiler.book.SmallTitle
import studio.script.compiler.book.TIMELINE_TOOL
import studio.script.compiler.book.input
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What the writer hears, and above all what the writer does not hear. */
internal class TwoPlacesCheckTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun twoSeededClashesAreFoundWithTheirLinesAndNothingElse() {
        val found = check(EVENING, SAME_EVENING, book = ROADS)
        assertEquals(
            setOf(ProblemCode.STORY_TWO_PLACES to Severity.WARNING),
            found.map { it.code to it.severity }.toSet(),
        )
        assertEquals(
            listOf(
                """
                Ash and Kit cannot be at West Library and at Old Mill at 21:05.
                seasons/s1/e1.story, line 3 · 21:05 · West Library · Kit: "The lamps are out."
                seasons/s1/e2.story, line 3 · 21:05 · Old Mill · Kit: "Nobody is here."
                Change a time or a place. If the two are one spot, add a [[road]] of 0 minutes to the timeline book.
                """.trimIndent(),
                """
                Nell cannot come from West Library to Yard in time: the way takes 12 minutes.
                seasons/s1/e1.story, line 4 · 21:20 · West Library · Nell: "I lock the desk."
                book/timeline.toml, line 5 · 21:27 · Yard · Tram ticket
                Change a time, a place or the [[road]] between them.
                """.trimIndent(),
            ),
            found.map { it.message },
        )
    }

    /** Seven minutes for a way of twelve. A ticket from about then clears her as soon as she may have come at 21:32. */
    @Test
    fun whoSaysAboutIsBelievedForThoseMinutes() {
        fun nell(about: String) = check(EVENING, book = "$ROADS\n$about").count { "Nell" in it.message }
        assertEquals(listOf(ONE, NONE), listOf("about = 4", "about = 5").map(::nell))
    }

    @Test
    fun waysOfPlayThatExcludeEachOtherNeverClash() {
        assertEquals(emptyList(), check(BRANCHES))
        assertEquals(ONE, check(BRANCHES.replace("HUT", "MILL")).size)
    }

    /** Without a road nobody knows how near the yard is, and the two scenes are one walk. */
    @Test
    fun scenesInARowShareAMinuteUnlessTheWayIsKnown() {
        val walk = EVENING.replace("21:40", "21:20").replace("21:38", "21:20")
        assertEquals(emptyList(), check(walk))
        val (told) = check(walk, book = ROADS.substringBefore("[[fact]]"))
        assertEquals("Ash cannot be at West Library and at Yard at 21:20.", told.message.lines().first())
    }

    @Test
    fun aClashThatAQuestionAsksForIsMeant() {
        val title = SmallTitle(temp.newFolder().toPath(), listOf(EVENING))
        val book = title.book("$ROADS\n$DESK")
        val pair = SetOf(setOf(Target.Pin(PinId("P01")), Target.Message(ThreadId("nell"), "are you coming")))
        assertEquals(TWO, TwoPlacesCheck(title.input(), book).check().size)
        assertEquals(emptyList(), TwoPlacesCheck(title.input(title.season.asking(pair)), book).check())
    }

    @Test
    fun onePaperIsOneWitness() {
        val title = SmallTitle(temp.newFolder().toPath(), listOf(EVENING), files = CallRecordBookTest.FILES)

        fun found(book: String) = TwoPlacesCheck(title.input(), title.book(book)).check().size
        assertEquals(NONE, found(CALLS))
        // The clue puts the phone in the yard while the first tower still holds it.
        assertEquals(ONE, found("$CALLS\n${ROADS.replace("nell", "red-phone").replace("21:27", "21:07")}"))
    }

    /** Only one of two ways led to the hut, so nobody can say where the player is when the clock strikes. */
    @Test
    fun aPlaceIsForgottenAfterABranch() {
        assertEquals(emptyList(), check(UNSURE, SAME_EVENING))
        val sure = UNSURE.lines().filterNot { it.trim().startsWith("%") }.joinToString("\n")
        assertEquals(ONE, check(sure, SAME_EVENING).size)
    }

    /** What is written, said on the phone, played from a tape or remembered puts nobody anywhere. */
    @Test
    fun whatIsNoPresenceIsNotHeard() {
        fun kit(script: String) = check(script).count { "Kit" in it.message.lines().first() }
        assertEquals(NONE, kit(NOT_THERE))
        assertEquals(ONE, kit(NOT_THERE.replace("Kit on the tape", "Kit")))
        val memory = NOT_THERE.replace("21:05 · You are at Bridge", "21:06 · You are at Bridge")
        assertEquals(NONE, kit(memory.replace("Kit on the tape", "Kit")))
        assertEquals(ONE, kit(NOT_THERE.replace("            * Calling · Kit · ringing\n", "")))
    }

    @Test
    fun theTitlesWeHaveGiveTheNumbersWrittenDown() {
        assertEquals(
            mapOf("_fixtures/mini" to NONE, "demo-two" to NONE, "tareekh" to NONE),
            WRITTEN.associateWith(::warnings),
        )
    }

    private fun check(
        vararg scripts: String,
        book: String? = null,
    ): List<Problem> {
        val title = SmallTitle(temp.newFolder().toPath(), scripts.toList())
        val compiled = title.season.problems.filter { it.code == ProblemCode.STORY_TWO_PLACES }
        assertEquals(TwoPlacesCheck(title.input()).check(), compiled)
        return TwoPlacesCheck(title.input(), book?.let(title::book)).check()
    }

    private fun CheckedSeason.asking(answer: Target): CheckedSeason {
        val option = OptionDef("These two", targets = listOf(answer))
        val question = InteractionDef(Presentation.TOOL, TIMELINE_TOOL, Resolution.RETRY, "?", null, listOf(option))
        return copy(
            episodes =
                episodes.map { lowered ->
                    val pack =
                        with(lowered.pack) { EpisodePack(header, ops, interactions + question, pages, pins, places) }
                    lowered.copy(pack = pack)
                },
        )
    }

    private fun warnings(title: String): Int {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/$title")).getOrNull())
        return source.manifest.seasons.sumOf { TwoPlacesCheck(input(source, checkSeason(source, it))).check().size }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        val WRITTEN = listOf("_fixtures/mini", "demo-two", "tareekh")
        const val EVENING = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 21:00 · You are at West Library · the lamps go out
            * 21:05 · Kit: "The lamps are out."
            * 21:20 · Nell: "I lock the desk."
            + P01 | Tram ticket | Stamped at 21.27.
            @ Nell
            21:38 Nell: Are you coming?
            * 21:40 · You are at Yard · Kit: "Mind the step."
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val SAME_EVENING = """
            = EP 2 | The same evening | 28 Feb 2028 | Somebody counts the returns again and finds one missing.
            * 21:01 · You are at Old Mill · the wheel stands still
            * 21:05 · Kit: "Nobody is here."
            ! 23:59 · Catalogue · Nothing is due.
        """
        val ROADS =
            """
            [[road]]
            from = "West Library"
            to = "Yard"
            minutes = 12
            [[fact]]
            source = "pin(P01)"
            who = "nell"
            place = "Yard"
            at = "28 Feb 2028 · 21:27"
            """.trimIndent()
        const val DESK = """
[[fact]]
source = 'message(nell, 21:38, "Are you")'
place = "West Library"
"""
        val CALLS =
            """
            [[lane]]
            id = "red-phone"
            name = "The red phone"
            [[calls]]
            id = "red-calls"
            of = "red-phone"
            places = { "Tower 1" = "West Library", "Tower 2" = "Yard" }
            rows = [
              { time = "21:05", way = "out", number = "+44 001", length = "4:32", tower = "Tower 1" },
              { time = "21:07", way = "out", number = "+44 001", length = "0:40", tower = "Tower 2" },
            ]
            """.trimIndent()
        const val UNSURE = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 20:00 · You are at West Library · the lamps go out
            ? Where do you look first?
            - [ok] The mill => You take the lane. {MILL}
            - [ok] The hut => You take the path. {HUT}
            % IF HUT | the path
            * 20:30 · You are at Hut · the door is open
            % END
            * 21:05 · The clock strikes. Kit: "Come in."
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val BRANCHES = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 20:00 · You are at West Library · the lamps go out
            ? Where do you look first?
            - [ok] The mill => You take the lane. {MILL}
            - [ok] The hut => You take the path. {HUT}
            % IF MILL | the lane
            * 21:05 · You are at Old Mill · Kit: "Nobody is here."
            % END
            * 21:05 · You are at Bridge · the water is high
            % IF HUT | the path
            * 21:05 · You are at Hut · Kit: "Come in."
            % END
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val NOT_THERE = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 21:05 · You are at West Library · Kit: "The lamps are out."
            * 21:05 · You are at Bridge · the water is high
            * 21:05 · You are at Yard · Kit on the tape: "Count them again."
            * 21:05 · You are at Hut · the line is bad
            * Calling · Kit · ringing
            * 21:05 · Kit: "Can you hear me?"
            ? What do you ask?
            - [ok] Where are you? => Kit: "At the mill."
            @ SMS · Kit
            21:05 Kit: I am at the mill.
            ! 23:20 · Catalogue · Nothing is due.
        """
    }
}
