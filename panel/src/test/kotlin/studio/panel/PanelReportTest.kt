package studio.panel

import org.junit.Test
import studio.script.model.seal.BuildMark
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `day kind line more`, one thing after the other. A name is only a name here; the file carries a mark. */
private val TWELVE =
    """
    1 solved 18 0, 2 finished 56, 2 said yes
    1 solved 18 0, 2 finished 56, 2 said yes
    1 solved 18 0, 2 finished 56, 2 said yes
    1 solved 18 0, 2 finished 56, 2 said yes
    1 miss 18 1, 1 solved 18 1, 2 stop 40 day, 28 finished 56, 28 said no
    1 miss 18 1, 1 solved 18 1, 2 stop 40 day, 28 finished 56, 28 said no
    1 miss 18 1, 1 miss 18 2, 1 solved 18 2, 3 left 40
    1 lost 18 what_to_do, 1 left 18
    1 miss 18 1, 20 left 18
    1 left 6
    1 solved 18 0, 5 stop 40 longer, 29 left 44
    1 solved 18 0, 2 lost 40, 3 lost 40 too_much, 30 finished 56
    """.trimIndent().lines()

private const val SEASON = 1
private const val EDITION = 7
private const val LAST_LINE = 56
private const val TODAY = 30
private const val ASKED = 1
private const val LONG_AGO = "16 left 6"
private const val YESTERDAY_IT_WAS_TOO_EARLY = "17 left 6"

class PanelReportTest {
    private val random = Random(EDITION.toLong())
    private val yes = PanelYes(ASKED, ASKED)

    private fun player(
        road: String,
        yes: PanelYes = this.yes,
    ): PanelFile {
        val mark = BuildMark.create(ByteArray(BuildMark.LENGTH).also(random::nextBytes))
        return PanelFile(mark, yes, road.split(", ").map(::record))
    }

    private fun record(text: String): PanelRecord {
        val (number, kind, third) = text.split(' ')
        val more = text.split(' ').last()
        val day = PanelDay(number.toInt())
        val at = PanelLine(SEASON, SEASON, third.toIntOrNull() ?: LAST_LINE, EDITION)
        return when (kind) {
            "left" -> PanelRecord.Left(at, day)
            "stop" -> PanelRecord.Stop(at, day, Away.valueOf(more.uppercase()))
            "miss" -> PanelRecord.Miss(at, day, MissKind.TOOL, more.toInt())
            "solved" -> PanelRecord.Solved(at, day, more.toInt())
            "lost" -> PanelRecord.Lost(at, day, LostWhy.entries.find { it.name == more.uppercase() })
            "said" -> PanelRecord.Answer(at, day, AfterQuestion.NEXT_TONIGHT, AfterAnswer.valueOf(more.uppercase()))
            else -> PanelRecord.Finished(at, day)
        }
    }

    private fun report(files: List<PanelFile>) = PanelReport.of(files, PanelDay(TODAY))

    private fun PanelReport.byLine() = lines.entries.associate { (at, counts) -> at.line to counts.toString() }

    @Test
    fun twelvePlayersGiveKnownCounts() {
        val silent = player("1 lost 18 who", yes = PanelYes(ASKED, road = ASKED))
        val report = report(TWELVE.map { player(it) } + silent)
        val expected =
            mapOf(
                "6" to "12: {SILENT=1, ANY=1}",
                "18" to
                    "11: {Solved(hint=0)=6, Missed(how=TOOL, option=null)=4, Solved(hint=1)=2, Solved(hint=2)=1, " +
                    "ANY=1, SAID_SO=1, Because(why=WHAT_TO_DO)=1, SILENT=1, Unsolved=1}",
                "40" to "9: {ANY=5, DAY=2, SILENT=1, LONGER=1, SAID_SO=1, Because(why=TOO_MUCH)=1}",
            )
        assertEquals(expected, report.byLine().mapKeys { it.key.toString() })
        assertEquals("[40, 6, 18]", report.worst(TODAY).map { it.line }.toString())
        assertEquals("[40]", report.worst(ASKED).map { it.line }.toString())
        assertEquals(
            "12: {Finished=7, Said(question=NEXT_TONIGHT, answer=YES)=4, Said(question=NEXT_TONIGHT, answer=NO)=2}",
            report.episodes.values
                .single()
                .toString(),
        )
        assertEquals(emptyList(), report.roads)
    }

    @Test
    fun withFourThereIsNoNumberAnywhere() {
        val four = TWELVE.takeLast(GroupCounts.SMALLEST.dec()).map { player(it) }
        val report = report(four)
        assertEquals(setOf("null"), report.byLine().values.toSet())
        assertEquals("[null]", report.episodes.values.toString())
        assertEquals(emptyList(), report.worst(TODAY))
        assertTrue(report(four + player(TWELVE.first())).byLine().values.any { it != "null" })
    }

    @Test
    fun aLineThatOnlyFourReachedSaysNothingEvenInALargePanel() {
        val early = List(GroupCounts.SMALLEST) { player("1 miss 6 1, 1 left 6") }
        val report = report(early + TWELVE.take(GroupCounts.SMALLEST.dec()).map { player(it) })
        assertEquals("null", report.byLine()[TWELVE.first().split(' ')[ASKED.inc()].toInt()])
        assertTrue(
            report
                .byLine()
                .values
                .first()
                .startsWith("9: "),
        )
    }

    @Test
    fun oneRoadIsShownOnlyWithTheYesForIt() {
        val open = player(TWELVE.last(), yes.copy(road = ASKED))
        val closed = player(TWELVE.last())
        val report = report(listOf(open, closed))
        assertEquals(listOf(open.mark), report.roads.map { it.mark })
        assertEquals(open.records, report.roads.single().records)
        val takenBack = open.copy(yes = yes, records = open.records + record("30 left 6"))
        assertEquals(emptyList(), report(listOf(takenBack, open)).roads)
        assertEquals(emptyList(), report(listOf(open, open.copy(yes = yes))).roads)
    }

    @Test
    fun theSameFileHandedInTwiceCountsOnce() {
        val files = TWELVE.map { player(it) }
        val early = files.map { it.copy(records = it.records.take(ASKED)) }
        assertEquals(report(files).byLine(), report(files + early + files).byLine())
        val alone = report(List(GroupCounts.SMALLEST) { files.first() })
        assertNull(alone.lines.values.single())
    }

    @Test
    fun fourteenDaysWithoutASignAreForGoodAndThirteenAreNot() {
        val gone = report(List(GroupCounts.SMALLEST) { player(LONG_AGO) })
        assertEquals(listOf("5: {SILENT=5, ANY=5}"), gone.byLine().values.toList())
        assertEquals(emptyMap(), report(List(GroupCounts.SMALLEST) { player(YESTERDAY_IT_WAS_TOO_EARLY) }).lines)
    }

    /** The writer changed the episode in between. Line 18 is then another line, and nobody who read the old one stands under it. */
    @Test
    fun theSameLineOfAnotherEditionIsAnotherLine() {
        val before = List(GroupCounts.SMALLEST) { player("20 left 40") }
        val changed = record("20 miss 18 1").at.copy(edition = EDITION.inc())
        val after = List(ASKED) { player(LONG_AGO).copy(records = listOf(PanelRecord.Lost(changed, PanelDay(TODAY)))) }
        assertNull(report(before + after).lines.getValue(changed))
    }

    /** An ending may stand in the middle of a script. Whoever got there is through, the lines behind it as well. */
    @Test
    fun whoeverFinishedHasPassedEveryLine() {
        val stopped = List(GroupCounts.SMALLEST) { player("1 stop 40 day, 2 finished 56") }
        val report = report(stopped + player("2 finished 30"))
        assertEquals(listOf("6: {ANY=5, DAY=5}"), report.byLine().values.toList())
    }

    @Test
    fun wordsComeWithoutAMarkAndOnlyWhenTicked() {
        val at = record("1 left 18").at
        val kept = PanelWords(at, PanelDay(TODAY), "kept")
        val given = kept.copy(text = "given", ticked = true)
        val file = player(TWELVE.first()).copy(words = listOf(kept, given))
        assertEquals(listOf(given), report(listOf(file, file)).words)
    }
}
