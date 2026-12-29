package studio.sim

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

internal class DeskRunTest {
    private val studio = SimStudio(Fixtures.repoRoot())
    private val data = LocalSimulation.mini

    @Test
    fun everyLineThatAnyRoadPlaysIsReachedByTheFewestMoves() {
        for (number in EPISODES) {
            val pack = data.episodes[number.dec()]
            val sources = LocalPacks.mini[number.dec()].sources
            val start = checkNotNull(data.start(number))
            val roads = AllRoads(pack, data.title.manifest.vocab, Vm.run(pack, start))
            val lengths = mutableMapOf<SourceRef, Int>()
            roads.ops.forEach { (pc, length) -> lengths.merge(sources.refs[pc], length, ::minOf) }
            roads.answers.forEach { (key, length) -> lengths[sources.options[key.interaction][key.option]] = length }
            assertTrue(lengths.size > MANY)

            for (line in (sources.refs + sources.options.flatten()).distinct()) {
                val desk = desk(number)
                assertEquals(line in lengths, desk.to(line), "Line ${line.line}")
                if (line !in lengths) continue
                val frame = desk.frame
                assertEquals(lengths[line], frame.journal.size, "Line ${line.line}")
                assertTrue(line == frame.lines.now || line in frame.lines.played, "Line ${line.line}")
                val replay = Replayer.replay(pack, start, Journal(frame.journal.toPersistentList()))
                assertEquals(hash(desk), WorldHash.of(assertIs<ReplayResult.Finished>(replay).step.world))
            }
        }
    }

    @Test
    fun backAfterAnyMoveIsTheStateBeforeIt() {
        repeat(WALKS) { walk ->
            val desk = desk(FIRST)
            var rng = Rng(walk.toLong())
            val states = mutableListOf(hash(desk))
            while (desk.frame.moves.isNotEmpty()) {
                val (move, next) = rng.nextInt(desk.frame.moves.size)
                rng = next
                desk.play(move)
                states.add(hash(desk))
            }
            for (state in states.reversed()) {
                assertEquals(state, hash(desk))
                desk.back()
            }
            assertEquals(states.first(), hash(desk))
        }
    }

    @Test
    fun oneRunVisitsAllLinesInAnyOrder() {
        val refs =
            LocalPacks.mini
                .first()
                .sources.refs
                .distinct()
        val desk = desk(FIRST)
        for (line in refs.reversed() + refs) {
            assertTrue(desk.to(line))
            assertTrue(line == desk.frame.lines.now || line in desk.frame.lines.played)
        }
        // The last line is on this road, so an earlier line of it only takes moves back.
        val road = desk.frame.journal
        assertTrue(desk.to(refs.first()))
        assertTrue(desk.to(refs.last()))
        assertEquals(road.size, desk.frame.journal.size)
    }

    @Test
    fun aForcedFlagStaysOnTheFaceOfTheRunUntilItIsTakenBack() {
        val desk = desk(SECOND)
        val natural = FlagId("KEPT") in desk.frame.step.world.flags
        val elsewhere = FlagId("ELSEWHERE")
        assertTrue(
            desk.to(
                LocalPacks.mini
                    .last()
                    .sources.refs
                    .last(),
            ),
        )
        val moves = desk.frame.journal
        val end = hash(desk)

        desk.force(elsewhere, true)
        desk.force(FlagId("KEPT"), natural)
        assertEquals(mapOf(elsewhere to true), desk.frame.forced)
        assertEquals(moves, desk.frame.journal, "A flag nobody reads keeps the moves")
        assertTrue(elsewhere in desk.frame.step.world.flags)
        repeat(moves.size) { desk.back() }
        assertEquals(mapOf(elsewhere to true), desk.frame.forced)

        desk.force(elsewhere, false)
        assertTrue(desk.frame.forced.isEmpty())
        assertTrue(
            desk.to(
                LocalPacks.mini
                    .last()
                    .sources.refs
                    .last(),
            ),
        )
        assertEquals(end, hash(desk))
    }

    @Test
    fun aForcedFlagDecidesWhichLinesHaveARoad() {
        val desk = desk(SECOND)
        val refs =
            LocalPacks.mini
                .last()
                .sources.refs
                .toSet()
        val before = refs.filter(desk::to).toSet()
        val natural = FlagId("KEPT") in desk.frame.step.world.flags
        desk.force(FlagId("KEPT"), !natural)
        val after = refs.filter(desk::to).toSet()
        assertTrue((before - after).isNotEmpty() && (after - before).isNotEmpty())
    }

    @Test
    fun aSilentLineStandsForTheNextOneAndAForeignFileForNone() {
        val refs =
            LocalPacks.mini
                .first()
                .sources.refs
        val silent = (refs.first().line..refs.last().line).first { line -> refs.none { it.line == line } }
        val next = refs.first { it.line > silent }
        val desk = desk(FIRST)
        assertTrue(desk.to(next.copy(line = silent)))
        assertTrue(next == desk.frame.lines.now || next in desk.frame.lines.played)
        assertFalse(desk.to(next.copy(file = "elsewhere")))
        assertFalse(desk.to(next.copy(line = refs.last().line.inc())))
        assertNull(studio.desk("mini", SECOND.inc()))
        assertNull(studio.desk("no-such-title", FIRST))
    }

    @Test
    fun theLastLineOfTheBiggestEpisodeIsFoundInTime() {
        val desk = assertNotNull(studio.desk("big", FIRST))
        val lines =
            LocalPacks.big
                .first()
                .sources.refs
                .distinct()
        for (line in lines.chunked(EACH) { it.first() }) assertTrue(desk.to(line), "Line ${line.line}")
        // Other builds share the computer, so the best of a few runs counts.
        val time =
            List(TRIES) {
                desk.reset()
                measureTime { assertTrue(desk.to(lines.last())) }
            }.min()
        System.out.appendLine("Desk: the last of ${lines.size} lines in $time, ${desk.frame.journal.size} moves")
        assertTrue(time < LIMIT_SECONDS.seconds)
    }

    private fun DeskRun.reset() = repeat(frame.journal.size) { back() }

    private fun desk(number: Int) = assertNotNull(studio.desk("mini", number))

    private fun hash(desk: DeskRun) = WorldHash.of(desk.frame.step.world)

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val MANY = 20
        const val WALKS = 20
        val EPISODES = FIRST..SECOND
        const val EACH = 25
        const val TRIES = 3
        const val LIMIT_SECONDS = 2
    }
}
