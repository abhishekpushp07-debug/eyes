package studio.panel

import org.junit.Test
import studio.script.model.seal.BuildMark
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
private const val NOBODY = 0
private const val QUESTION = 18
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
        return PanelFile(mark, yes, road.split(", ").map(::record), paper = PanelPaper(PanelDay(TODAY)))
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
            "broken" -> PanelRecord.Broken(at, day, BrokenHow.valueOf(more.uppercase()))
            "lost" -> PanelRecord.Lost(at, day, LostWhy.entries.find { it.name == more.uppercase() })
            "said" -> PanelRecord.Answer(at, day, AfterQuestion.NEXT_TONIGHT, AfterAnswer.valueOf(more.uppercase()))
            else -> PanelRecord.Finished(at, day)
        }
    }

    private fun report(files: List<PanelFile>) = PanelReport.of(files)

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

    /** Open roads stand beside the counts. Four who keep theirs to themselves could be read off as what is left over. */
    @Test
    fun aCountMinusTheOpenRoadsNeverLeavesFewerThanFive() {
        for (row in listOf("4 1 -", "1 4 -", "1 5 6", "5 4 5", "5 0 5")) {
            val (open, closed, players) = row.split(' ').map(String::toIntOrNull)
            val shown = List(checkNotNull(open)) { player(TWELVE.first(), yes.copy(road = ASKED)) }
            val report = report(shown + List(checkNotNull(closed)) { player("1 stop 18 day, 2 finished 56") })
            val told =
                report.lines.values
                    .single()
                    ?.players to
                    report.episodes.values
                        .single()
                        ?.players
            assertEquals(players to players, told, row)
        }
    }

    /** One line of the script became two steps, and the question is the second. Together they are one place. */
    @Test
    fun severalStepsOfOneLineAreOnePlace() {
        val his =
            List(GroupCounts.SMALLEST) { player("1 miss 17 1, 1 solved 18 0, 2 lost 17, 3 lost 18, 4 finished 56") }
        val report = PanelReport.of(his) { if (it.line == QUESTION) it.copy(line = QUESTION.dec()) else it }
        val expected = "5: {Missed(how=TOOL, option=null)=5, Solved(hint=0)=5, ANY=5, SAID_SO=5}"
        assertEquals(mapOf(QUESTION.dec() to expected), report.byLine())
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

    /** It stands there as our fault. Only who says himself that he was lost was lost by the story as well. */
    @Test
    fun whoeverStopsWhereItBrokeWasNotLostByTheStory() {
        val gone = List(GroupCounts.SMALLEST) { player("16 broken 18 fell") }
        assertEquals(listOf("5: {Broke(how=FELL)=5}"), report(gone).byLine().values.toList())
        assertEquals(emptyList(), report(gone).worst(TODAY))
        val lost = report(gone + player("16 broken 18 backup, 17 lost 18"))
        val expected = "6: {Broke(how=FELL)=5, Broke(how=BACKUP)=1, ANY=1, SAID_SO=1}"
        assertEquals(listOf(expected), lost.byLine().values.toList())
    }

    /** The writer changed the episode in between. Line 18 is then another line, and nobody who read the old one stands under it. */
    @Test
    fun theSameLineOfAnotherEditionIsAnotherLine() {
        val before = List(GroupCounts.SMALLEST) { player("20 left 40") }
        val changed = record("20 miss 18 1").at.copy(edition = EDITION.inc())
        val after = List(ASKED) { player(LONG_AGO).copy(records = listOf(PanelRecord.Lost(changed, PanelDay(TODAY)))) }
        assertNull(report(before + after).lines.getValue(changed))
    }

    /** Eight opened it and five of them held the old build: then the evenings of the other three can be worked out. */
    @Test
    fun noNumberStandsOverTwoEditions() {
        val five = List(GroupCounts.SMALLEST) { player("1 lost 18, 2 finished 56") }
        val three =
            five.drop(ASKED.inc()).map { his ->
                val new =
                    PanelRecord.Finished(
                        his.records
                            .last()
                            .at
                            .copy(edition = EDITION.inc()),
                        PanelDay(TODAY),
                    )
                player(LONG_AGO).copy(records = listOf(new))
            }
        val told = report(five + three).episodes.values
        assertEquals(listOf("5: {Finished=5}"), told.mapNotNull { it?.toString() })
        assertEquals(ASKED, told.count { it == null })
    }

    /** An ending may stand in the middle of a script. Whoever got there is through, the lines behind it as well. */
    @Test
    fun whoeverFinishedHasPassedEveryLine() {
        val stopped = List(GroupCounts.SMALLEST) { player("1 stop 40 day, 2 finished 56") }
        val report = report(stopped + player("2 finished 30"))
        assertEquals(listOf("6: {ANY=5, DAY=5}"), report.byLine().values.toList())
    }

    /** He took his yes back and deleted his page. That file knows nothing any more, and it is still his last word. */
    @Test
    fun aYesThatWasTakenBackAndErasedHolds() {
        val files = TWELVE.map { player(it, yes.copy(road = ASKED)) }
        val empty = files.first().copy(yes = PanelYes(ASKED), records = emptyList())
        val report = report(files + empty)
        assertEquals(files.drop(ASKED).map { it.mark }, report.roads.map { it.mark })
        assertTrue(
            report.episodes.values
                .single()
                .toString()
                .startsWith("11: "),
        )
    }

    /** What the phone really hands in after a no: a file without any record. Then four are left, and four are too few. */
    @Test
    fun fiveOfWhomOneTookHisYesBackSayNothing() {
        val five = List(GroupCounts.SMALLEST) { player(TWELVE.last(), yes.copy(road = ASKED)) }
        val old = five.first()
        val new = assertNotNull(PanelFile.read(old.copy(yes = PanelYes(ASKED)).text()))
        assertEquals(emptyList(), new.records)
        assertTrue(report(five).lines.values.any { it != null })
        for (files in listOf(five + new, listOf(new) + five)) {
            assertTrue((report(files).lines.values + report(files).episodes.values).all { it == null })
            assertEquals(five.drop(ASKED).map { it.mark }, report(files).roads.map { it.mark })
        }
    }

    /** In which order the files lie there says nothing: that is only the time of a file, and it changes with every copy. */
    @Test
    fun theLastThingHeSaidHoldsInBothOrdersOfHisFiles() {
        val others = TWELVE.drop(ASKED).map { player(it) }
        val old = player(TWELVE.first(), PanelYes(ASKED, ASKED, ASKED, PanelDay(ASKED)))
        val no = PanelYes(ASKED, day = PanelDay(TODAY))
        val erased = old.copy(yes = no, records = emptyList())
        val sameDay = old.copy(yes = old.yes.copy(counts = null))
        val undated = old.copy(yes = PanelYes(ASKED))
        for ((last, isIn) in listOf(erased to false, old.copy(yes = no) to false, sameDay to false, undated to true)) {
            for (his in listOf(listOf(old, last), listOf(last, old))) {
                val report = report(others + his)
                val everybody = (others + his).distinctBy { it.mark }.size - if (isIn) NOBODY else ASKED
                assertEquals(
                    everybody,
                    report.episodes.values
                        .single()
                        ?.players,
                    "$last",
                )
                assertEquals(everybody, report.handed.size)
                assertEquals(isIn, report.roads.any { it.mark == old.mark })
                assertEquals(listOf(old.mark).filter { isIn }, report.roads.map { it.mark })
            }
        }
        val again = old.copy(yes = old.yes.copy(day = PanelDay(TODAY)))
        assertEquals(
            TWELVE.size,
            report(others + old.copy(yes = no.copy(day = PanelDay(LAST_LINE - TODAY))) + again).handed.size,
        )
    }

    @Test
    fun whatHeDeletedAndUntickedSinceIsNoLongerThere() {
        val said = PanelWords(record("1 left 18").at, PanelDay(ASKED), "gravel", ticked = true)
        val old =
            player(
                TWELVE.last(),
                yes.copy(road = ASKED),
            ).copy(words = listOf(said), paper = PanelPaper(PanelDay(ASKED)))
        val new = old.copy(records = emptyList(), words = emptyList(), paper = PanelPaper(PanelDay(TODAY)))
        assertEquals(listOf(said), report(listOf(old)).words)
        for (his in listOf(listOf(old, new), listOf(new, old))) {
            assertEquals(emptyList(), report(his).words)
            assertEquals(emptyList(), report(his).roads.single().records)
        }
    }

    @Test
    fun nobodyIsGoneBecauseHisFileIsOld() {
        val gone = List(GroupCounts.SMALLEST) { player(LONG_AGO) }
        for (handed in listOf(null, PanelDay(TODAY - ASKED))) {
            val report = report(gone.map { it.copy(paper = PanelPaper(handed)) })
            assertEquals(emptyMap(), report.lines, "handed in on $handed")
            assertEquals(List(GroupCounts.SMALLEST) { handed }, report.handed)
        }
        val asked = gone.map { it.copy(paper = PanelPaper(PanelDay(ASKED))) } + gone
        assertEquals(listOf("5: {SILENT=5, ANY=5}"), report(asked).byLine().values.toList())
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
