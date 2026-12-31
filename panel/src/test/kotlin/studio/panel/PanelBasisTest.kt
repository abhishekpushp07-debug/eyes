package studio.panel

import org.junit.Test
import studio.script.model.seal.BuildMark
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val NOTHING = 0
private const val ONE = 1
private const val THREE = 3
private const val FOUR = 4
private const val FIVE = GroupCounts.SMALLEST
private const val SEVEN = 7
private const val TWENTY = 20
private const val END = 50
private const val LONG = PanelReport.SILENT_DAYS

/** Whoever kept yesterday's page sees what the numbers have moved by. That may never be the evening of one player. */
class PanelBasisTest {
    private val random = Random(SEVEN.toLong())
    private val shut = PanelYes(ONE, ONE)
    private val open = shut.copy(road = ONE)
    private val today = PanelDay(TWENTY)
    private val first = PanelLine(ONE, ONE, NOTHING, ONE)
    private val second = first.copy(episode = first.episode.inc())

    private fun lost(
        line: Int,
        day: Int = ONE,
        episode: PanelLine = first,
    ) = PanelRecord.Lost(episode.copy(line = line), PanelDay(day))

    private fun end(
        day: Int = ONE,
        episode: PanelLine = first,
    ) = PanelRecord.Finished(episode.copy(line = END), PanelDay(day))

    private fun player(
        vararg records: PanelRecord = arrayOf(lost(THREE), end()),
        yes: PanelYes = shut,
        handed: Int? = SEVEN,
    ) = PanelFile(
        BuildMark.create(ByteArray(BuildMark.LENGTH).also(random::nextBytes)),
        yes,
        records.toList(),
        paper = PanelPaper(handed?.let(::PanelDay)),
    )

    private fun players(number: Int) = List(number) { player() }

    /** He played on and handed in again. */
    private fun PanelFile.later(
        vararg more: PanelRecord,
        yes: PanelYes = this.yes,
    ) = copy(yes = yes, records = records + more, paper = PanelPaper(PanelDay(checkNotNull(paper.handed).number.inc())))

    /** The next page, after what the last one left in the folder. */
    private fun PanelBasis.page(
        files: List<PanelFile>,
        day: PanelDay = today,
    ) = PanelBasis.read(text()).next(files, day)

    private fun page(
        files: List<PanelFile>,
        day: PanelDay = today,
    ) = PanelBasis.read("").next(files, day)

    private fun PanelBasis.opened(episode: PanelLine = first) = report.episodes[episode]?.players

    /** Everything the page says of one line, or nothing. */
    private fun PanelBasis.told(line: Int) = report.lines[first.copy(line = line)]?.toString()

    private fun PanelBasis.numbers() = "${report.lines} ${report.episodes}"

    @Test
    fun oneMoreFileMovesNothingAndTheFifthMovesAll() {
        val all = players(TWENTY)
        var last = page(emptyList())
        for (number in ONE..TWENTY) {
            last = last.page(all.take(number))
            assertEquals((number / FIVE * FIVE).takeIf { it > NOTHING }, last.opened(), "$number files")
            assertEquals(all.take(number), last.handedIn, "a road does not wait")
        }
    }

    /** Else he would stand there as one who went no further, and his way home would be the evening of one player. */
    @Test
    fun nobodyIsCountedInTheMiddleOfHisEvening() {
        val four = players(FOUR)
        val his = player(lost(THREE))
        val soon = PanelDay(LONG)
        assertEquals(null, page(four + his, soon).opened())
        val gone = his.later(lost(ONE, ONE.inc(), second))
        for (through in listOf(his.later(end()) to soon, gone to soon, his to PanelDay(LONG.inc()))) {
            assertEquals(FIVE, page(four + his, soon).page(four + through.first, through.second).opened())
        }
    }

    /** What moved the numbers then would be his alone. */
    @Test
    fun whatSomebodySaysAfterHeWasCountedIsNotAdded() {
        val all = players(FIVE)
        val before = page(all)
        val more =
            PanelRecord.Answer(
                first.copy(line = END),
                PanelDay(ONE),
                AfterQuestion.NEXT_TONIGHT,
                AfterAnswer.YES,
            )
        val after = before.page(all.drop(ONE) + all.first().later(more, lost(SEVEN)))
        assertEquals(before.numbers(), after.numbers())
        val next = after.page(all + players(FIVE))
        assertEquals("10: {ANY=10, SAID_SO=10}", next.told(THREE))
        assertEquals(null, next.told(SEVEN))
    }

    /** What is in a sum has no name any more. If the numbers fell when he goes, they would fall by his evening. */
    @Test
    fun whoeverLeavesMovesNothingAndNothingOfHimStays() {
        val all = players(SEVEN)
        val his = all.first()
        val others = all.drop(ONE)
        val no = his.later(yes = PanelYes(ONE, day = today))
        val erased = his.later().copy(records = emptyList())
        val before = page(all)
        val gone = before.without(his.mark.shown)
        assertFalse(his.mark.shown in gone.text())
        for (next in listOf(gone.page(others), before.page(others + no), before.page(others + erased))) {
            assertEquals(before.numbers(), next.numbers())
            assertEquals(SEVEN + FIVE, next.page(others + erased + players(FIVE)).opened())
        }
    }

    /** A folder that is kept in step with a phone is not always whole. */
    @Test
    fun aFileThatWasAwayForAMomentIsNotCountedTwice() {
        val all = players(SEVEN)
        val after = page(all).page(all.drop(THREE)).page(all).page(all + players(FOUR))
        assertEquals(SEVEN, after.opened())
    }

    @Test
    fun ofAPanelThatHasShrunkBelowFiveThereIsNoNumber() {
        val all = players(SEVEN)
        val few = page(all).page(all.take(FOUR))
        assertTrue((few.report.lines + few.report.episodes).values.all { it == null })
        assertEquals(SEVEN, few.page(all.take(FIVE)).opened())
    }

    /** Whoever shows his road is seen anyway, so nobody has to wait for him, and he for nobody. */
    @Test
    fun anOpenRoadGoesOnAtOnceAndHidesNobody() {
        val five = players(FIVE)
        val his = player(lost(THREE), yes = open)
        val both = page(five + his)
        assertEquals(FIVE.inc(), both.opened())
        val on = both.page(five + his.later(lost(SEVEN), end()) + player(yes = open))
        assertEquals("7: {ANY=1, SAID_SO=1}", on.told(SEVEN))
        assertEquals("5: {ANY=5, SAID_SO=5}", both.without(his.mark.shown).page(five).told(THREE))
        assertEquals(
            null,
            page(players(FOUR) + his + player(yes = open)).opened(),
            "four and two are not five who hide",
        )
        assertEquals(
            FIVE,
            page(players(FOUR) + List(FIVE) { player(yes = open) }).opened(),
            "only those whose road is open",
        )
    }

    /** Beside the last page four whole roads would be the evening of the fifth, who said no to his. */
    @Test
    fun aRoadThatIsOpenedLateLeavesOutWhatWasCounted() {
        val all = players(FIVE)
        val four = all.take(FOUR).map { it.later(lost(ONE, ONE.inc(), second), yes = open) }
        val before = page(all)
        val after = before.page(four + all.last())
        assertTrue(after.isRoadCut)
        assertEquals(List(FOUR) { listOf(lost(ONE, ONE.inc(), second)) }, after.report.roads.map { it.records })
        assertEquals(before.report.episodes[first].toString(), after.report.episodes[first].toString())
        assertEquals(before.told(THREE), after.told(THREE))
    }

    /** Everybody who had the last page knows them, so they hide nobody. */
    @Test
    fun whoeverTakesHisRoadBackIsNoneOfTheFive() {
        val four = players(FOUR)
        val shown = page(four.map { it.copy(yes = open) } + player())
        val after = shown.page(four.map { it.later() } + player())
        assertTrue(after.isRoadCut)
        assertEquals(null, after.opened())
        assertEquals(FIVE, after.page(four + players(FIVE)).opened())
    }

    /** Only one of them handed in late enough. That one of them "never came back" would be his name. */
    @Test
    fun silenceIsToldOnlyWhereFiveHadTheTimeForIt() {
        val his = player(lost(THREE), handed = LONG.inc())
        val late = List(FOUR) { player(handed = LONG.inc()) }
        assertEquals("6: {ANY=6, SAID_SO=6}", page(players(FIVE) + his).told(THREE))
        assertEquals("9: {ANY=9, SAID_SO=9}", page(players(FOUR) + late.drop(ONE) + his + player()).told(THREE))
        assertEquals("5: {ANY=5, SAID_SO=5, SILENT=1}", page(late + his).told(THREE))
    }

    /** Whose evening it was nobody can say: exchange any two of the five and the page is the same. */
    @Test
    fun anyOfTheFiveCouldHaveBeenIt() {
        val five = List(FIVE) { player(lost(it.inc()), lost(SEVEN + it), end(it.inc())) }
        val told = page(five).numbers()
        for (one in five.indices) {
            for (two in five.indices) {
                val swapped = five.toMutableList()
                swapped[one] = five[one].copy(records = five[two].records)
                swapped[two] = five[two].copy(records = five[one].records)
                assertEquals(told, page(swapped).numbers())
            }
        }
    }

    @Test
    fun aDamagedMemoryIsRefused() {
        val text = page(players(FIVE)).text()
        for (bad in listOf(text.drop(ONE), text.dropLast(ONE), "[]", text.replace("SAID_SO", "SAID"))) {
            assertTrue(runCatching { PanelBasis.read(bad) }.exceptionOrNull() is IllegalArgumentException, bad)
        }
    }
}
