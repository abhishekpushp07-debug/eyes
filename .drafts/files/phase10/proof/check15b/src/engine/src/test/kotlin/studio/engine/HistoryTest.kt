package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import studio.engine.director.RevealedWorld
import studio.engine.save.SaveCodec
import studio.engine.session.History
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.measureTimedValue

internal class HistoryTest {
    @Test
    fun openingTwoThreadsReplaysOnceAndAppendsOnlyTheVisibleCurrentPrefix() = runTest {
        val (title, first) = sample()
        val prior = finishedEpisode(title.manifest.id.value, SECONDS)
        val season = checkNotNull(SaveCodec.decode(SaveCodec.encode(prior.after)).getOrNull()).season
        val second = sample(episode = NEXT).second
        val world = playFirstRight(second, World.start(title, second, season.carryFor(NEXT))).world
        val view = RevealedWorld(world, world.seq.dec(), second)
        val thread =
            prior.world.threads.keys.first {
                prior.world.threads.getValue(it).items.isNotEmpty() && view.items(OpContext.InThread(it)).isNotEmpty()
            }
        var reads = NONE
        val history = History(title) {
            reads++
            first
        }
        assertEquals(NONE, reads)
        val rows = history.thread(thread, season, view)
        val previous = prior.world.threads.getValue(thread).items
        val current = view.items(OpContext.InThread(thread))
        assertTrue(rows.filter { it.history }.map { it.item } == previous)
        assertTrue(rows.filterNot { it.history }.map { it.item } == current)
        assertTrue(rows.zipWithNext().all { (before, after) -> before.seq < after.seq })
        assertEquals(prior.world.seq + current.first().seq, rows[previous.size].seq)
        history.thread(prior.world.threads.keys.first { it != thread }, season, view)
        assertEquals(FIRST, reads)
    }

    @Test
    fun incompatibleReplayCannotShowAPartialThreadOrChangeTheResult() = runTest {
        val (title, pack) = sample()
        val prior = finishedEpisode(title.manifest.id.value, SECONDS)
        val result = prior.after.season.results.single()
        val damaged = result.copy(replay = result.replay.copy(codes = persistentListOf(Int.MAX_VALUE)))
        val season = SeasonState().record(damaged)
        val view = RevealedWorld(prior.world, prior.world.seq, pack)
        val thread = prior.world.threads.keys.first()
        assertTrue(History(title) { pack }.thread(thread, season, view).isEmpty())
        assertEquals(result.carry, season.results.single().carry)
    }

    @Test
    fun oneFreshEpisodeOfHistoryLoadsInUnderTenMilliseconds() = runTest {
        val (title, pack) = sample(referenceId)
        val completed = finishedEpisode(referenceId, SECONDS)
        val thread = completed.world.threads.maxBy { it.value.items.size }.key
        val view = RevealedWorld(completed.world, completed.world.seq, pack)
        val samples =
            List(SAMPLES) {
                val (rows, elapsed) =
                    measureTimedValue { History(title) { pack }.thread(thread, completed.after.season, view) }
                assertTrue(rows.map { it.item } == completed.world.threads.getValue(thread).items)
                elapsed.inWholeMicroseconds
            }
        val median = samples.sorted()[SAMPLES / HALF]
        System.out.appendLine("Episode 1 history median $median us")
        assertTrue(median < MAX_US)
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val NEXT = 2
        const val SECONDS = 70L
        const val SAMPLES = 11
        const val HALF = 2
        const val MAX_US = 10_000L
    }
}
