package studio.panel

import org.junit.Test
import studio.script.model.seal.BuildMark
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val ONE = 1
private const val FIVE = GroupCounts.SMALLEST
private const val SEVEN = 7
private const val TEN = 10

/** Two pages, one after the other, are two numbers for one line. What lies between them may never be one player. */
class PanelBasisTest {
    private val random = Random(SEVEN.toLong())
    private val counts = PanelYes(ONE, ONE)
    private val road = counts.copy(road = ONE)

    private fun player(yes: PanelYes = counts): PanelFile {
        val mark = BuildMark.create(ByteArray(BuildMark.LENGTH).also(random::nextBytes))
        val here = PanelLine(ONE, ONE, ONE, ONE)
        return PanelFile(mark, yes, listOf(PanelRecord.Lost(here, PanelDay(ONE))), paper = PanelPaper(PanelDay(ONE)))
    }

    private fun players(number: Int) = List(number) { player() }

    /** He played on and handed in again. His older file still lies there. */
    private fun PanelFile.later(yes: PanelYes = this.yes): PanelFile {
        val next = PanelRecord.Stop(records.first().at, PanelDay(SEVEN), Away.LONGER)
        return copy(yes = yes, records = records + next, paper = PanelPaper(PanelDay(SEVEN)))
    }

    /** The next page, after what the last one left in the folder. */
    private fun PanelBasis.page(files: List<PanelFile>) = PanelBasis.read(text()).next(files)

    private fun page(files: List<PanelFile>) = PanelBasis.read("").next(files)

    @Test
    fun oneMoreFileMovesNothingAndTheFifthMovesAll() {
        val all = players(TEN)
        var last = page(all.take(FIVE))
        assertEquals(all.take(FIVE).toSet() to false, last.counted.toSet() to last.isHeld)
        for (number in FIVE.inc()..<TEN) {
            last = last.page(all.take(number))
            assertEquals(all.take(FIVE).toSet() to true, last.counted.toSet() to last.isHeld, "$number files")
            assertEquals(all.take(number), last.handedIn, "a road does not wait")
        }
        assertEquals(all.toSet() to false, last.page(all).run { counted.toSet() to isHeld })
    }

    @Test
    fun whatOnePlayerBringsOnHisNextEveningWaitsForFourOthers() {
        val all = players(SEVEN)
        val first = page(all)
        val four = all + all.take(FIVE.dec()).map { it.later() }
        val held = first.page(all + all.first().later()).page(four)
        assertEquals(all.toSet() to true, held.counted.toSet() to held.isHeld)
        val five = held.page(four + all[FIVE.dec()].later())
        assertEquals(all.take(FIVE).map { it.later() } + all.drop(FIVE), five.counted)
    }

    /** The numbers would fall by exactly what he did. */
    @Test
    fun whoeverLeavesOrTakesHisYesBackTakesTheCountsWithHim() {
        val all = players(SEVEN)
        val no = all.first().later(yes = PanelYes(ONE, day = PanelDay(SEVEN)))
        val gone = page(all).without(all.first().mark.shown)
        assertFalse(all.first().mark.value in gone.text())
        val others = all.drop(ONE)
        for (next in listOf(page(all).page(all + no), gone.page(others))) {
            assertEquals(emptyList<PanelFile>() to true, next.counted to next.isHeld)
            val four = next.page(others + others.take(FIVE.dec()).map { it.later() })
            assertEquals(others.size to false, four.counted.size to four.isHeld, "he was the first of five")
        }
        val few = others.take(FIVE.dec())
        assertEquals(few, page(all.take(FIVE)).page(few).counted, "too few for any number")
    }

    /** Whoever shows his road is seen anyway, so nobody has to wait for him, and he for nobody. */
    @Test
    fun anOpenRoadGoesOnAtOnce() {
        val shut = players(FIVE)
        val open = player(road)
        val both = page(shut + open)
        assertEquals(FIVE.inc(), both.counted.size)
        val on = both.page(shut + open + open.later() + player(road))
        assertEquals(SEVEN to false, on.counted.size to on.isHeld)
        assertTrue(open.later() in on.counted)
        val away = both.without(open.mark.shown).page(shut)
        assertEquals(shut.toSet() to false, away.counted.toSet() to away.isHeld)
    }

    /** The counts never held them, so they moved nothing. */
    @Test
    fun fewerThanFiveWhoKeepTheirRoadStandInNobodysWay() {
        val few = players(FIVE.dec())
        val open = List(FIVE) { player(road) }
        val next = page(few + open).page(few.map { it.later() } + open.map { it.later() })
        assertFalse(next.isHeld)
        assertEquals(open.map { it.later() } + few.map { it.later() }, next.counted.sortedBy { it.yes.road == null })
    }
}
