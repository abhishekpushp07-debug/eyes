@file:Suppress("MagicNumber") // A made-up panel: players, chances, days and steps.

package studio.panel

import org.junit.Test
import studio.script.model.seal.BuildMark
import java.util.Random
import kotlin.test.assertTrue

private const val ONE = 1
private const val THREE = 3
private const val FIVE = GroupCounts.SMALLEST
private const val SEEDS = 150
private const val STEPS = 250
private const val TWELVE = 12
private const val TWENTY = 20

/**
 * The writer keeps every page he ever got and takes everything they print from everything else: a road from a count, the
 * whole from its parts, yesterday's page from today's. What is left may speak of five or more, or of nobody.
 */
class TwoPagesTest {
    @Test
    fun nothingThatPagesPrintLeavesFewerThanFive() {
        var moved = 0
        repeat(SEEDS) { seed ->
            val panel = MadeUpPanel(seed.toLong())
            repeat(STEPS) { panel.step() }
            moved += panel.reader.moves
        }
        assertTrue(moved > SEEDS, "a page that never moves gives nobody away, and is of no use: $moved")
    }
}

/** What a page says of those who keep their road to themselves: how many there are, and what they did. */
private data class Hidden(
    val players: Int,
    val facts: Map<PanelFact, Int>,
)

/** Somebody who wants to know. He forgets nothing, and has nothing but what stands on the pages. */
private class Reader {
    /** For each page the hidden part of every number, for each edition of an episode. Its own number stands at line 0. */
    private val pages = mutableListOf<Map<PanelLine, Map<PanelLine, Hidden>>>()
    var moves = 0

    /** [everIn] says who has ever been in an edition, whether he is still there or not. */
    fun look(
        basis: PanelBasis,
        everIn: Map<PanelLine, Set<BuildMark>>,
        story: () -> String,
    ) {
        val now = hidden(basis)
        for ((episode, numbers) in now) {
            for ((at, his) in numbers) enough(his.players, "at $at", story)
            val most = everIn[episode].orEmpty().size
            assertTrue(numbers.getValue(episode).players <= most, "somebody counts twice in $episode\n${story()}")
        }
        for ((number, page) in pages.withIndex()) {
            for (episode in page.keys intersect now.keys) {
                val (old, new) = page.getValue(episode) to now.getValue(episode)
                if (old == new) continue
                val came = new.getValue(episode).players - old.getValue(episode).players
                val where = "in $episode between page $number and page ${pages.size}"
                enough(came, where, story)
                if (came == 0) same(old, new) { "$where\n${story()}" }
            }
        }
        val last = pages.lastOrNull().orEmpty()
        if (last == now) return
        moves += now.count { (episode, new) -> new[episode]?.players != last[episode]?.get(episode)?.players }
        pages += now
    }

    /** Nobody came in, so no number may move, and none may appear: a line that said nothing told that nothing was there. */
    private fun same(
        old: Map<PanelLine, Hidden>,
        new: Map<PanelLine, Hidden>,
        where: () -> String,
    ) {
        for (at in old.keys + new.keys) {
            val (one, two) = old[at] to new[at]
            val isSame = if (one == null || two == null) (one ?: two)?.facts.isNullOrEmpty() else one == two
            assertTrue(isSame, "$at says $one and then $two ${where()}")
        }
    }

    /** Every number without what the open roads beside it tell. */
    private fun hidden(basis: PanelBasis): Map<PanelLine, Map<PanelLine, Hidden>> {
        val open =
            basis.handedIn
                .groupBy { it.mark }
                .values
                .map { Player(it) }
                .filter { it.yes.road != null }

        fun GroupCounts<PanelFact>.without(theirs: List<Set<PanelFact>>): Hidden {
            val told = theirs.flatten().groupingBy { it }.eachCount()
            val left = answers.associateWith { of(it) - (told[it] ?: 0) }.filterValues { it != 0 }
            return Hidden(players - theirs.size, left)
        }

        val episodes =
            basis.report.episodes.map { (at, told) ->
                at to told?.without(open.filter { at in it.episodes }.map { it.said(at) })
            }
        val lines =
            basis.report.lines.map { (at, told) ->
                val here = open.filter { at.whole in it.episodes && it.farthest(at.whole) >= at.line }
                at to told?.without(here.map { it.facts()[at].orEmpty() })
            }
        return (episodes + lines)
            .mapNotNull { (at, left) -> left?.let { at to it } }
            .groupBy { (at, _) -> at.whole }
            .mapValues { it.value.toMap() }
    }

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
    private val everIn = mutableMapOf<PanelLine, MutableSet<BuildMark>>()
    private val told = mutableListOf("seed $seed")
    private var kept = ""

    /** The writer changes the script, and not everybody has the new build. */
    private var newest = ONE
    private var today = PanelDay(ONE)

    /** What can happen on a day, and how often in all these chances. */
    private val ways: List<Pair<Int, (PanelFile?) -> Unit>> =
        listOf(
            5 to { _ -> if (phones.size < TWENTY) join() },
            30 to { his -> his?.hands("plays on") { copy(records = records + evening()) } },
            1 to { his -> his?.hands("does nothing new") { this } },
            1 to { his -> his?.hands("opens his road") { copy(yes = yes.copy(road = ONE, day = today)) } },
            1 to { his -> his?.hands("closes his road") { copy(yes = yes.copy(road = null, day = today)) } },
            1 to { his -> his?.hands("erases his page") { copy(records = emptyList()) } },
            1 to { his -> his?.hands("says no") { copy(yes = PanelYes(ONE, day = today)) } },
            1 to { his -> his?.hands("says yes") { copy(yes = yes.copy(counts = ONE, day = today)) } },
            1 to { _ -> away += phones.keys.filter { random.nextBoolean() } },
            1 to { _ -> away.clear() },
            1 to { his -> his?.leaves() },
            1 to { _ -> if (random.nextInt(3) == 0) newest++ },
            1 to { _ -> today = PanelDay(today.number + PanelReport.SILENT_DAYS) },
        )

    fun step() {
        today = PanelDay(today.number.inc())
        val his = phones.values.toList().let { if (it.isEmpty()) null else it[random.nextInt(it.size)] }
        var chance = random.nextInt(ways.sumOf { it.first })
        ways.first { (often, _) -> (chance < often).also { chance -= often } }.second(his)
        if (random.nextInt(3) == 0) return
        val basis = PanelBasis.read(kept).next((folder - away).values.flatten(), today)
        told += "page on $today: ${basis.report.episodes}"
        reader.look(basis, everIn) { told.joinToString("\n") }
        kept = basis.text()
    }

    private fun join() {
        val yes = PanelYes(ONE, ONE, ONE.takeIf { random.nextInt(4) == 0 }, today)
        PanelFile(newMark(), yes).hands("joins") { copy(records = evening()) }
    }

    /** A few lines further, or from the end into the next episode. Now and then an update gives him another edition. */
    private fun PanelFile.evening(): List<PanelRecord> {
        if (yes.counts == null) return emptyList()
        val at = next(records.lastOrNull())
        return listOf(
            when (random.nextInt(6)) {
                0 -> PanelRecord.Lost(at, today)
                1 -> PanelRecord.Stop(at, today, Away.DAY)
                2 -> PanelRecord.Left(at, today)
                3 -> PanelRecord.Miss(at, today, MissKind.TOOL, ONE)
                else -> PanelRecord.Finished(at, today)
            },
        )
    }

    private fun next(last: PanelRecord?): PanelLine {
        val here =
            when {
                last == null -> {
                    PanelLine(ONE, ONE, ONE, newest)
                }

                last is PanelRecord.Finished -> {
                    PanelLine(
                        ONE,
                        last.at.episode
                            .inc()
                            .coerceAtMost(THREE),
                        ONE,
                        newest,
                    )
                }

                random.nextInt(TWELVE) == 0 -> {
                    last.at.copy(edition = newest)
                }

                else -> {
                    last.at
                }
            }
        return here.copy(line = (here.line + random.nextInt(FIVE)).coerceAtMost(TWELVE))
    }

    private fun PanelFile.hands(
        what: String,
        change: PanelFile.() -> PanelFile,
    ) {
        val new = change().copy(paper = PanelPaper(today))
        told += "$today ${mark.shown} $what: ${new.records.lastOrNull()}, ${new.yes}"
        phones[mark] = new
        folder[mark] = (if (random.nextBoolean()) folder[mark].orEmpty() else emptyList()) + new
        for (record in new.records) everIn.getOrPut(record.at.whole, ::mutableSetOf) += mark
    }

    private fun PanelFile.leaves() {
        told += "$today ${mark.shown} leaves"
        phones -= mark
        folder -= mark
        kept = PanelBasis.read(kept).without(mark.shown).text()
    }

    private fun newMark() = BuildMark.create(ByteArray(BuildMark.LENGTH).also(random::nextBytes))
}
