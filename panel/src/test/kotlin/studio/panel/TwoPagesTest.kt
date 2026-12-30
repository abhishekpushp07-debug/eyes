@file:Suppress("MagicNumber") // A made-up panel: players, chances, days and steps.

package studio.panel

import org.junit.Test
import studio.script.model.seal.BuildMark
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ONE = 1
private const val FIVE = GroupCounts.SMALLEST
private const val SEEDS = 400
private const val STEPS = 60
private const val TWELVE = 12

/**
 * The writer keeps every page he ever got and lays any two of them beside each other. He takes away what the open roads
 * tell him. What is left may be the evenings of five or more, or of nobody.
 */
class TwoPagesTest {
    @Test
    fun noTwoPagesEverGiveOnePlayerAway() {
        var moved = 0
        repeat(SEEDS) { seed ->
            val panel = MadeUpPanel(seed.toLong())
            repeat(STEPS) { panel.step() }
            moved += panel.reader.moves
        }
        assertTrue(moved > SEEDS, "a page that never moves gives nobody away, and is of no use")
    }

    /** With `--watch` the page is written while a folder is kept in step: a file goes, and comes back with an evening more. */
    @Test
    fun aFileThatIsAwayForAMomentMovesNothing() {
        val all = closed(FIVE)
        val back = all.drop(ONE) + all.first().later()
        val after = page(all).page(all.drop(ONE)).page(back)
        assertEquals(all.toSet() to true, after.counted.toSet() to after.isHeld)
        val twelve = closed(TWELVE)
        val some = page(twelve).page(twelve.drop(FIVE)).page(twelve.drop(ONE) + twelve.first().later())
        assertTrue(some.isHeld, "the page with seven is not the only one he has")
    }

    /** Four roads and one evening are not five evenings: the roads tell which part of the difference is theirs. */
    @Test
    fun whoeverOpensHisRoadMovesNothing() {
        val all = closed(TWELVE)
        val four = all.take(FIVE.dec()).map { it.later(open) }
        val after = page(all).page(four + all[FIVE].later() + all.drop(FIVE.inc()) + all[FIVE.dec()])
        assertEquals(all.associate { it.mark to it.records }, after.counted.associate { it.mark to it.records })
        assertTrue(after.isHeld)
    }

    /** Beside the last page four whole roads are the evening of the fifth, who said no to his. */
    @Test
    fun aRoadThatIsOpenedLaterBeginsThere() {
        val all = closed(FIVE)
        val four = all.take(FIVE.dec()).map { it.later(open) }
        val after = page(all).page(four + all.last())
        val roads = PanelReport.of(after.handedIn).roads
        assertEquals(four.map { it.mark to it.records.drop(ONE) }, roads.map { it.mark to it.records })
        assertEquals(all.map { it.records }, after.counted.map { it.records })
    }

    /** Everybody who had the last page knows them, so they hide nobody. */
    @Test
    fun whoeverTakesHisRoadBackIsNoneOfTheFive() {
        val four = closed(FIVE.dec())
        val one = closed(ONE)
        val shut = four.map { it.later() } + one
        for (between in listOf(shut, one)) {
            val after = page(four.map { it.copy(yes = open) } + one).page(between).page(shut)
            assertEquals(
                emptyList(),
                PanelReport
                    .of(after.counted)
                    .lines.values
                    .filterNotNull(),
            )
        }
    }

    /** He took his yes back, had his page deleted and came in again. What he deleted is counted no more. */
    @Test
    fun anErasedEveningIsNoLongerCounted() {
        val all = closed(TWELVE)
        val empty = all.first().later().copy(records = emptyList())
        for (his in listOf(empty, empty.later().copy(yes = open))) {
            val after = page(all).page(all.drop(ONE) + his)
            assertEquals(emptyList<PanelFile>() to true, after.counted to after.isHeld)
        }
    }

    /** Six testers and an evening each: the page has to move, or nobody looks at it. */
    @Test
    fun sixWhoPlayEveryEveningMoveTheNumbersEveryEvening() {
        var six = closed(FIVE.inc())
        var last = page(six)
        repeat(FIVE) {
            six = six.map { it.later() }
            val waits = six.indices.map { last.page(six.take(it) + last.handedIn.drop(it)).waitsFor }
            assertEquals(listOf(0, 4, 3, 2, 1, 0), waits)
            last = last.page(six)
            assertEquals(six.toSet() to false, last.counted.toSet() to last.isHeld)
        }
    }

    private companion object {
        val random = Random(FIVE.toLong())
        val counts = PanelYes(ONE, ONE)
        val open = counts.copy(road = ONE)

        fun closed(number: Int) =
            List(number) { PanelFile(newMark(random), counts, paper = PanelPaper(PanelDay(0))).later() }

        /** One evening more, handed in the day after. */
        fun PanelFile.later(yes: PanelYes = this.yes): PanelFile {
            val day = PanelDay(checkNotNull(paper.handed).number.inc())
            val next = PanelRecord.Lost(PanelLine(ONE, ONE, day.number, ONE), day)
            return copy(yes = yes.copy(day = day), records = records + next, paper = PanelPaper(day))
        }

        fun page(files: List<PanelFile>) = PanelBasis.read("").next(files)

        fun PanelBasis.page(files: List<PanelFile>) = PanelBasis.read(text()).next(files)
    }
}

private fun newMark(random: Random) = BuildMark.create(ByteArray(BuildMark.LENGTH).also(random::nextBytes))

/** Somebody who wants to know. He forgets nothing. */
private class Reader {
    /** Who stands under the numbers of a page and with what. That is what he tries to find out. */
    private val pages = mutableListOf<Map<BuildMark, Set<Any>>>()

    /** For each page the players at each line that has a number. */
    private val crowds = mutableListOf<List<Set<BuildMark>>>()
    private val roads = mutableMapOf<BuildMark, Set<PanelRecord>>()
    var moves = 0

    fun look(
        basis: PanelBasis,
        story: () -> String,
    ) {
        for (road in PanelReport.of(basis.handedIn).roads) roads[road.mark] = roads[road.mark].orEmpty() + road.records
        val people = basis.counted.map { Player(listOf(it)) }
        crowds +=
            PanelReport.of(basis.counted).lines.filterValues { it != null }.map { (at, counts) ->
                val here = people.filter { it.reached(at) }
                here.filter { here.size == counts?.players || it.yes.road != null }.map { it.mark }.toSet()
            }
        val shown = crowds.last().flatten()
        val now = people.filter { it.mark in shown }.associate { it.mark to it.tells() }
        if (now.isNotEmpty() && now != pages.lastOrNull { it.isNotEmpty() }) moves++
        pages += now
        for ((number, page) in pages.withIndex()) {
            for (crowd in crowds[number]) {
                enough(
                    crowd.count { isHidden(it, page.getValue(it)) },
                    "on page $number",
                    story,
                )
            }
            // A page without numbers tells nothing about them.
            if (page.isEmpty() || now.isEmpty()) continue
            val changed = (page.keys + now.keys).count { isHidden(it, page[it].orEmpty() xor now[it].orEmpty()) }
            enough(changed, "between page $number and page ${pages.lastIndex}", story)
        }
    }

    /** What he did, and that nothing came from him for two weeks. A number says that too, without any new evening. */
    private fun Player.tells(): Set<Any> {
        val isSilent = facts().values.any { PanelFact.Loss.SILENT in it }
        return if (isSilent) records.toSet() + PanelFact.Loss.SILENT else records.toSet()
    }

    private infix fun Set<Any>.xor(other: Set<Any>) = this - other + (other - this)

    /** An open road tells its silence as well. */
    private fun isHidden(
        mark: BuildMark,
        told: Set<Any>,
    ) = !roads[mark]?.plus(PanelFact.Loss.SILENT).orEmpty().containsAll(told)

    private fun enough(
        players: Int,
        where: String,
        story: () -> String,
    ) = assertTrue(players == 0 || players >= FIVE, "$players alone $where\n${story()}")
}

/** Players who come, play, change their mind and go, and a folder that is not always whole. */
private class MadeUpPanel(
    seed: Long,
) {
    val reader = Reader()
    private val random = Random(seed)
    private val phones = mutableMapOf<BuildMark, PanelFile>()
    private val folder = mutableMapOf<BuildMark, List<PanelFile>>()
    private val away = mutableSetOf<BuildMark>()
    private val told = mutableListOf("seed $seed")
    private var kept = ""
    private var today = PanelDay(ONE)

    /** What can happen on a day, and how often in all these chances. */
    private val ways: List<Pair<Int, (PanelFile?) -> Unit>> =
        listOf(
            4 to { _ -> if (phones.size < TWELVE) join() },
            11 to { his -> his?.hands("plays on") { copy(records = records + evening()) } },
            1 to { his -> his?.hands("opens his road") { copy(yes = yes.copy(road = ONE, day = today)) } },
            1 to { his -> his?.hands("closes his road") { copy(yes = yes.copy(road = null, day = today)) } },
            1 to { his -> his?.hands("erases his page") { copy(records = emptyList()) } },
            1 to { his -> his?.hands("says no") { copy(yes = PanelYes(ONE, day = today)) } },
            1 to { his -> his?.hands("says yes") { copy(yes = yes.copy(counts = ONE, day = today)) } },
            1 to { _ -> away += phones.keys.filter { random.nextBoolean() } },
            1 to { _ -> away.clear() },
            1 to { his -> his?.leaves() },
        )

    fun step() {
        today = PanelDay(today.number.inc())
        val his = phones.values.toList().let { if (it.isEmpty()) null else it[random.nextInt(it.size)] }
        var chance = random.nextInt(ways.sumOf { it.first })
        ways.first { (often, _) -> (chance < often).also { chance -= often } }.second(his)
        if (random.nextInt(3) == 0) return
        val basis = PanelBasis.read(kept).next((folder - away).values.flatten())
        told += "page with ${basis.counted.size}" + if (basis.isHeld) ", held" else ""
        reader.look(basis) { told.joinToString("\n") }
        kept = basis.text()
    }

    private fun join() {
        val yes = PanelYes(ONE, ONE, ONE.takeIf { random.nextInt(4) == 0 }, today)
        PanelFile(newMark(random), yes).hands("joins") { copy(records = evening()) }
    }

    private fun PanelFile.evening(): List<PanelRecord> {
        if (yes.counts == null) return emptyList()
        val line = records.size.inc().coerceAtMost(random.nextInt(TWELVE).inc())
        return listOf(PanelRecord.Lost(PanelLine(ONE, ONE, line, ONE), today))
    }

    private fun PanelFile.hands(
        what: String,
        change: PanelFile.() -> PanelFile,
    ) {
        val new = change().copy(paper = PanelPaper(today))
        told += "${mark.shown} $what: ${new.records.size} records, ${new.yes}"
        phones[mark] = new
        folder[mark] = (if (random.nextBoolean()) folder[mark].orEmpty() else emptyList()) + new
    }

    private fun PanelFile.leaves() {
        told += "${mark.shown} leaves"
        phones -= mark
        folder -= mark
        kept = PanelBasis.read(kept).without(mark.shown).text()
    }
}
