package studio.engine

import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.history
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.ProblemCode
import studio.kernel.StoryInstant
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class HistoryReplayTest {
    @Test
    fun completedJournalsProduceTheSameWorldWithOrWithoutStepPublication() {
        val (title, pack) = sample()
        repeat(ROUTES) { index ->
            val seed = index.toLong()
            val start = World.start(title, pack, seed = seed)
            val journal = Journal(randomPlay(pack, start, seed).toPersistentList())
            val regular = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal)).step
            assertEquals(Block.Ended, regular.block)
            assertTrue(regular.world == Replayer.history(pack, start, journal))
        }
    }

    @Test
    fun replayingAPinFromAnEarlierChatKeepsTheFollowingMessagesInTheirThreads() {
        val (title, pack) = sample(referenceId)
        val completed = finishedEpisode(referenceId, seconds = ELAPSED_SECONDS)
        val current = assertNotNull(completed.before.current)
        assertTrue(current.journal.inputs.any { it is Input.PinIt })
        val start = World.start(title, pack, current.carry, current.seed)
        val replay = assertNotNull(Replayer.history(pack, start, current.journal))
        assertTrue(replay.threads == completed.world.threads)
    }

    @Test
    fun anIncompleteRejectedOrOverlongJournalCannotReturnHistory() {
        val (title, pack) = sample()
        val start = World.start(title, pack)
        var journal = Journal()
        for (input in randomPlay(pack, start, SEED)) {
            val regular = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal)).step
            assertEquals(Status.RUNNING, regular.world.status)
            assertNull(Replayer.history(pack, start, journal))
            journal = journal.append(input)
        }
        assertNotNull(Replayer.history(pack, start, journal))
        val invalid = Input.Choose(Int.MAX_VALUE, Int.MAX_VALUE)
        val corrupt = Journal((journal.inputs.dropLast(ONE) + invalid).toPersistentList())
        for (bad in listOf(corrupt, journal.append(Input.Send))) {
            val rejected = assertIs<ReplayResult.Rejected>(Replayer.replay(pack, start, bad))
            assertEquals(bad.inputs.lastIndex, rejected.index)
            assertNull(Replayer.history(pack, start, bad))
        }
    }

    @Test
    fun aFaultAfterTwoSendsDiscardsTheTranscriptAndKeepsTheLiveCheckpoint() {
        val (title, sample) = sample()
        val start = World.start(title, sample)
        val time = StoryInstant(MINUTE)
        val first =
            sample.ops
                .filterIsInstance<Op.Say>()
                .first()
                .copy(from = start.player, at = time)
        val second = first.copy(at = null)
        val pack = EpisodePack(sample.header, listOf(first, second, Op.Ask(Int.MAX_VALUE)))
        val journal = Journal().append(Input.Send).append(Input.Send)
        val regular = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal)).step
        assertEquals(Block.Faulted, regular.block)
        assertEquals(ProblemCode.ENGINE_OP_INVALID, regular.world.fault?.code)
        assertEquals(time, regular.world.clock)
        val checkpoint = assertNotNull(regular.lastGood)
        assertEquals(time, checkpoint.clock)
        assertEquals(checkpoint.seq.inc(), regular.world.seq)
        assertNull(Replayer.history(pack, start, journal))
    }

    private companion object {
        const val ELAPSED_SECONDS = 0L
        const val ONE = 1
        const val ROUTES = 16
        const val SEED = 12L
        const val MINUTE = 95L
    }
}
