package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorSnapshot
import studio.engine.director.RevealLoop
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.session.PlayTime
import studio.engine.session.ReplayCodes
import studio.engine.session.compact
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.testkit.EngineDriver
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CompactionTest {
    @Test
    fun onlyForegroundIntervalsCountAndShortIntervalsAccumulate() {
        val (title, pack) = sample()
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock) }, { it.state }).use { v ->
            val timer = PlayTime(v.clock, RESUMED)
            v.advance(FIRST_PART)
            timer.pause()
            v.advance(AWAY)
            timer.pause()
            assertEquals(RESUMED, timer.seconds)
            timer.resume()
            v.advance(SECOND_PART.dec())
            timer.resume()
            assertEquals(RESUMED, timer.seconds)
            v.advance(TICK)
            assertEquals(RESUMED.inc(), timer.seconds)
        }
    }

    @Test
    fun reopeningCreditsEachForegroundSecondOnceToBothEpisodeAndTitle() {
        val store = AtomicStore(MemoryFileSpace())
        SaveRig(store).use { rig ->
            for (visit in FIRST..VISITS) {
                val session = rig.open()
                rig.time.advance(RESUMED * SECOND_MS)
                rig.close(session)
                val saved = checkNotNull(store.load().getOrNull())
                assertEquals(visit * RESUMED, saved.current?.playSeconds)
                assertEquals(visit * RESUMED, saved.playSeconds)
                rig.time.advance(AWAY)
            }
        }
    }

    /** Else the compaction would have lost its sense (decision 129). */
    @Test
    fun onTheLongestEveningTheRecordWithEverythingInItIsSmallerThanItsJournal() {
        val titles = listOf("big", Fixtures.read(CATALOG).lineSequence().first())
        val (before, after) =
            titles
                .map { finishedEpisode(it, PLAY_SECONDS) }
                .map { SaveCodec.encode(it.before).size to SaveCodec.encode(it.after).size }
                .maxBy { it.first }
        System.out.appendLine("Longest compaction $before to $after bytes")
        assertTrue(after < before, "$before to $after bytes")
    }

    @Test
    fun theLastMiniRevealReplacesTheJournalWithASmallerReadOnlyRecord() {
        val (title, pack) = sample()
        val episode = finishedEpisode(title.manifest.id.value, PLAY_SECONDS)
        val before = episode.before
        assertEquals(before, before.compact(title, pack, episode.world))
        val saved = episode.after
        assertNull(saved.current)
        val result = saved.season.results.single()
        assertEquals(PLAY_SECONDS, result.playSeconds)
        assertNotEquals(ZERO, result.journalHash)
        assertTrue(result.replay.codes.isNotEmpty())
        val old = SaveCodec.encode(before)
        val bytes = SaveCodec.encode(saved)
        // The name of the edition is as long in the longest episode as in this shortest one, so it is weighed alone.
        val nameless = saved.season.copy(results = persistentListOf(result.copy(edition = "")))
        val told = SaveCodec.encode(saved.copy(season = nameless)).size
        // Who was where and which chats he has are there on purpose, a little for each chat and person (decision 129).
        val alone = result.copy(edition = "", carry = result.carry.copy(facts = null))
        val bare = saved.season.copy(results = persistentListOf(alone))
        val record = SaveCodec.encode(saved.copy(season = bare)).size
        System.out.appendLine("Mini compaction ${old.size} to $record bytes, ${bytes.size} with its edition")
        assertTrue(record < old.size)
        assertTrue(told - record <= FACT * (title.cast.threads.size + title.cast.contacts.size))
        assertTrue(bytes.size - told <= EDITION)
        assertEquals(pack.header.structureHash, result.edition)
        val restored = checkNotNull(SaveCodec.decode(bytes).getOrNull())
        val compact = restored.season.results.single()
        val journal = ReplayCodes(title, pack, compact).journal()
        val replay = Replayer.replay(pack, World.start(title, pack, seed = compact.replay.seed), journal)
        val end = assertIs<ReplayResult.Finished>(replay)
        assertEquals(WorldHash.of(episode.world), WorldHash.of(end.step.world))
    }

    private companion object {
        const val ZERO = 0L
        const val PLAY_SECONDS = 71L
        const val RESUMED = 12L
        const val FIRST_PART = 650L
        const val SECOND_PART = 350L
        const val TICK = 1L
        const val VISITS = 3
        const val EDITION = 64
        const val FACT = 16
        const val CATALOG = "script/model/src/test/fixtures/catalog-ids.txt"
        const val SECOND_MS = 1_000L
        const val AWAY = 120_000L
    }
}

internal data class FinishedEpisode(
    val before: SaveFile,
    val after: SaveFile,
    val world: World,
)

/** The final input was accepted, but the director has not yet revealed the end of the step. */
internal fun finishedEpisode(
    id: String,
    seconds: Long,
): FinishedEpisode {
    var journal = Journal()
    var revealed = NONE
    val driver =
        EngineDriver.forTitle(id) { step, input ->
            if (input != null) journal = journal.append(input)
            if (step.world.result == null) revealed = step.world.seq
        }
    driver.start(FIRST)
    val world = driver.runPolicy(FirstRight).world
    val (title, pack) = driver.fixture
    val current =
        CurrentEpisode(
            world.episode,
            pack.header.contentHash,
            pack.header.structureHash,
            journal = journal,
            director = DirectorSnapshot(revealed = revealed, locked = false),
            opIndex = world.cursor.pc,
            playSeconds = seconds,
            totalOps = pack.ops.size,
        )
    val file = SaveFile(title.manifest.id, title.manifest.version, current = current, playSeconds = seconds)
    val ended = current.copy(director = DirectorSnapshot(revealed = world.seq, ended = true))
    val after = file.copy(current = ended).compact(title, pack, world)
    return FinishedEpisode(file, after, world)
}

private const val FIRST = 1
private const val NONE = 0
