package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import studio.engine.director.RevealedWorld
import studio.engine.save.AtomicStore
import studio.engine.save.SaveCodec
import studio.engine.session.History
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryTable
import studio.testkit.Bench
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class HistoryTest {
    @Test
    fun openingTwoThreadsReplaysOnceAndAppendsOnlyTheVisibleCurrentPrefix() =
        runTest {
            val (title, first) = sample()
            val prior = finishedEpisode(title.manifest.id.value, SECONDS)
            val season = checkNotNull(SaveCodec.decode(SaveCodec.encode(prior.after)).getOrNull()).season
            val second = sample(episode = NEXT).second
            val world = playFirstRight(second, World.start(title, second, season.carryFor(NEXT))).world
            val view = RevealedWorld(world, world.seq.dec(), second)
            val thread =
                prior.world.threads.keys.first {
                    prior.world.threads
                        .getValue(it)
                        .items
                        .isNotEmpty() && view.items(OpContext.InThread(it)).isNotEmpty()
                }
            var reads = NONE
            val history =
                History(title) {
                    reads++
                    first
                }
            assertEquals(NONE, reads)
            val rows = history.thread(thread, season, view)
            val previous =
                prior.world.threads
                    .getValue(thread)
                    .items
            val current = view.items(OpContext.InThread(thread))
            assertTrue(rows.filter { it.history }.map { it.item } == previous)
            assertTrue(rows.filterNot { it.history }.map { it.item } == current)
            assertTrue(rows.zipWithNext().all { (before, after) -> before.seq < after.seq })
            assertEquals(prior.world.seq + current.first().seq, rows[previous.size].seq)
            history.thread(
                prior.world.threads.keys
                    .first { it != thread },
                season,
                view,
            )
            assertEquals(FIRST, reads)
        }

    @Test
    fun theSessionCanReadACompactedThreadAfterAdvancingToTheNextEpisode() {
        val prior =
            finishedEpisode(
                sample()
                    .first.manifest.id.value,
                SECONDS,
            )
        val slot = AtomicStore(MemoryFileSpace())
        checkNotNull(slot.save(prior.after).getOrNull())
        SaveRig(slot).use { rig ->
            val session = rig.open()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            assertTrue(session.journal.inputs.isEmpty())
            session.intent(Intent.StartEpisode(NEXT))
            rig.time.advance(NOW)
            assertNull(session.state.value.lastRejection)
            assertEquals(NEXT, session.world.episode.episode)
            val thread = prior.world.threads.maxBy { it.value.items.size }
            var rows = emptyList<HistoryItem>()
            rig.time.scope.launch { rows = session.history(thread.key) }
            rig.time.advance(NOW)
            assertTrue(rows.isNotEmpty())
            assertTrue(rows.filter { it.history }.map { it.item } == thread.value.items)
            checkOperations(rig, session, rows)
            assertTrue(session.journal.inputs.isEmpty())
            rig.close(session)
        }
    }

    private fun checkOperations(
        rig: SaveRig,
        session: TitleSession,
        rows: List<HistoryItem>,
    ) {
        val pack = sample().second
        val written = rows.filter { it.history && it.op != null }
        assertTrue(written.isNotEmpty())
        for (row in written) {
            val op = pack.ops[checkNotNull(row.op)]
            assertEquals((row.item as? Item.Bubble)?.body, (op as? Op.Say)?.body)
        }
        var past = emptyList<RevealedWorld>()
        rig.time.scope.launch { past = session.pastEpisodes(session.state.value) }
        rig.time.advance(NOW)
        val end = past.single()
        assertEquals(FIRST, end.raw.episode.episode)
        assertEquals(end.raw.seq, end.revealed)
        assertEquals(written.map { it.op }, written.map { end.pcOf(it.item.seq) })
    }

    @Test
    fun incompatibleReplayCannotShowAPartialThreadOrChangeTheResult() =
        runTest {
            val (title, pack) = sample()
            val prior = finishedEpisode(title.manifest.id.value, SECONDS)
            val result =
                prior.after.season.results
                    .single()
            val damaged = result.copy(replay = result.replay.copy(codes = persistentListOf(Int.MAX_VALUE)))
            val season = SeasonState().record(damaged)
            val view = RevealedWorld(prior.world, prior.world.seq, pack)
            val thread =
                prior.world.threads.keys
                    .first()
            assertTrue(History(title) { pack }.thread(thread, season, view).isEmpty())
            assertEquals(result.carry, season.results.single().carry)
        }

    /** Two options that changed places have the same numbers and leave other things behind. One thing more is an update. */
    @Test
    fun anEveningThatTheScriptTellsOtherwiseIsNotShown() =
        runTest {
            val (title, pack) = sample()
            val prior = finishedEpisode(title.manifest.id.value, SECONDS)
            val result =
                prior.after.season.results
                    .single()
            val (thread) =
                prior.world.threads.entries
                    .first { it.value.items.any { row -> row.seq > NONE } }

            suspend fun shown(
                flags: Set<FlagId>,
                hints: Int = NONE,
            ): Boolean {
                val attempts = result.attempts.map { it.copy(hints = hints) }.toPersistentList()
                val carry = result.carry.copy(flags = flags.toPersistentSet())
                val recorded = result.copy(carry = carry, attempts = attempts)
                val view = RevealedWorld(prior.world, prior.world.seq, pack)
                return History(title) { pack }.thread(thread, SeasonState().record(recorded), view).isNotEmpty()
            }
            assertTrue(result.flags.isNotEmpty())
            assertTrue(shown(result.flags))
            assertTrue(shown(result.flags, hints = FIRST), "he took one that the writer has taken out since")
            assertTrue(shown(result.flags.drop(FIRST).toSet()))
            assertTrue(shown(result.flags + FlagId("ELSEWHERE")), "no option leaves it any more, so it says nothing")
            val others = pack.interactions.flatMap { def -> def.options.flatMap { it.flags } } - result.flags
            assertFalse(shown(result.flags + others.first()))
        }

    @Test
    fun aFinishedEpisodeGivesUpItsOperationsButNotItsTables() =
        runTest {
            val (title, pack) = sample()
            val picture = StoryTable("picture", PhoneTurns.serializer(), picture = true)
            val turns = PhoneTurns(PhoneId("ash"), ContactId("ash"))
            val tables = mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(turns))
            val pictures = mapOf(picture.name to picture.encode(turns), "stage.1" to picture.encode(turns))
            val full = pack.withTables(tables, pictures).withFirstAuthoredTime(StoryClock(NINE))
            val season = finishedEpisode(title.manifest.id.value, SECONDS).after.season
            val next = EpisodeKey(title.manifest.id, pack.header.season, NEXT)
            val past = History(title) { full }.episodes(next, season).single()
            val kept = assertNotNull(past.pack)
            assertTrue(kept.ops.isEmpty())
            assertTrue(kept.direction.keys.none { it.startsWith("stage.") })
            assertEquals(turns, PhoneTurns.TABLE.of(kept))
            assertEquals(turns, picture.of(kept))
            assertEquals(full.interactions, kept.interactions)
            assertEquals(StoryClock(NINE), past.openingMinute?.clock)
            assertEquals(full.header.date, past.episodeDate)
        }

    @Test
    fun oneFreshEpisodeOfHistoryLoadsInUnderTenMilliseconds() =
        runTest {
            val (title, pack) = sample(referenceId)
            val completed = finishedEpisode(referenceId, SECONDS)
            val thread =
                completed.world.threads
                    .maxBy { it.value.items.size }
                    .key
            val view = RevealedWorld(completed.world, completed.world.seq, pack)
            // Warm up the VM with fresh instances. No measured load can reuse an earlier transcript.
            repeat(WARMUP) {
                val history = History(title) { pack }
                for ((id, state) in completed.world.threads) {
                    assertTrue(history.thread(id, completed.after.season, view).map { it.item } == state.items)
                }
            }
            val loads = mutableListOf<List<HistoryItem>>()
            val median =
                Bench.ownMedianMs(NONE, SAMPLES) {
                    loads += runBlocking { History(title) { pack }.thread(thread, completed.after.season, view) }
                }
            val shown =
                completed.world.threads
                    .getValue(thread)
                    .items
            assertTrue(loads.all { rows -> rows.map { it.item } == shown })
            System.out.appendLine("Episode 1 history median $median ms")
            assertTrue(median < MAX_MS)
        }

    /** He brings another save while the disk still reads the evenings of the first. None of them may stay behind. */
    @Test
    fun aReadingThatWasBrokenOffLeavesNoEveningOfItsSeason() =
        runTest {
            val (title, pack) = sample()
            val prior = finishedEpisode(title.manifest.id.value, SECONDS)
            val result =
                prior.after.season.results
                    .single()
            val key = prior.world.episode.copy(episode = NEXT)
            val history = History(title) { if (it.episode == NEXT) awaitCancellation() else pack }
            val both = SeasonState().record(result).record(result)
            val reading = launch { history.episodes(key.copy(episode = NEXT.inc()), both) }
            testScheduler.runCurrent()
            reading.cancelAndJoin()
            val other = result.copy(replay = result.replay.copy(codes = persistentListOf(Int.MAX_VALUE)))
            assertEquals(NONE, history.episodes(key, SeasonState().record(other)).size)
            assertEquals(FIRST, history.episodes(key, SeasonState().record(result)).size)
        }

    private companion object {
        const val NOW = 0L
        const val NONE = 0
        const val FIRST = 1
        const val NEXT = 2
        const val SECONDS = 70L
        const val NINE = 540
        const val WARMUP = 8
        const val SAMPLES = 11
        const val MAX_MS = 10.0
    }
}
