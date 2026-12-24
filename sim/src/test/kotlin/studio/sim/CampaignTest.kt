package studio.sim

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Dump
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import java.nio.file.Files
import java.util.BitSet
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class CampaignTest {
    private val options = List(OPTIONS) { Move(it, MoveKind.CHOOSE, OptionKey(ONE, it)) }

    @Test
    fun fourHundredSeasonsAreIdenticalAcrossSchedules() {
        val campaign =
            Campaign<Int, Int>(TWO) { _, episode, before, policy, rng ->
                assertEquals(episode == ONE, before == null)
                val move = policy.choose(options, emptyList(), rng)
                val world = (before ?: ZERO) + move.input
                val ops = BitSet().apply { set(world) }
                RunTrace(
                    listOf(move.input),
                    world,
                    ExecutionCounts(ops, mapOf(requireNotNull(move.key) to ONE), emptyMap()),
                    Stop.ENDED,
                )
            }
        val serial = campaign.run(RUNS, ONE_LONG, threads = ONE).report
        assertEquals(serial, campaign.run(RUNS, ONE_LONG, threads = FOUR).report)
        assertEquals(serial, campaign.run(RUNS, ONE_LONG, threads = FOUR).report)
        assertEquals(listOf(RUNS, RUNS), serial.stops.map { it[Stop.ENDED] })
        assertTrue(serial.ops.last().length() > serial.ops.first().length())
    }

    @Test
    fun theFirstSavedJournalReproducesAnInvalidEnding() {
        val data = LocalSimulation.mini
        val source = data.episodes.first()
        val ops = source.ops.map { if (it is Op.Lock && it.endsEpisode) Op.Jump(source.ops.size) else it }
        val bad =
            EpisodePack(
                source.header,
                ops,
                source.interactions,
                source.pages,
                source.pins,
                source.places,
                source.assets,
                source.direction,
            )
        val start = World.start(data.title, bad)
        val broken = Campaign<World, Input>(ONE) { _, _, _, _, rng -> Bot.play(bad, start, FirstRight(), rng) }
        val file = Files.createTempFile("bad-ending", ".journal")
        try {
            val report = broken.run(FAULT_RUNS, SEED, threads = FOUR) { writeFailure(file, it) }.report
            assertEquals(FAULT_RUNS, report.stops.single()[Stop.FAULTED])
            val lines = Files.readAllLines(file)
            assertTrue(readEarlier(lines.first(), ONE).isEmpty())
            val accepted = lines.drop(ONE).map { Json.decodeFromString(Input.serializer(), it) }
            assertTrue(accepted.isNotEmpty())
            assertEquals(report.failures.first().journal, accepted)
            val journal = Journal(accepted.toPersistentList())
            val replay = assertIs<ReplayResult.Finished>(Replayer.replay(bad, start, journal))
            assertEquals(Block.Faulted, replay.step.block)
            val control = Replayer.replay(source, World.start(data.title, source), journal)
            assertEquals(Block.Ended, assertIs<ReplayResult.Finished>(control).step.block)
            writeFailure(file, null)
            assertFalse(Files.exists(file))
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun replayFromTheHeaderKeepsTheActualFirstEpisodeCarry() {
        val data = LocalSimulation.mini
        val source = data.episodes.first()
        val start = World.start(data.title, source)
        val canonical = checkNotNull(data.start(TWO))
        val next = data.episodes.last()
        val trace =
            generateSequence(SEED) { it.inc() }
                .take(RUNS)
                .map { Bot.play(source, start, Random(), Rng(it)) }
                .first { World.start(data.title, next, checkNotNull(it.world.result).carry) != canonical }
        val carried = World.start(data.title, next, checkNotNull(trace.world.result).carry)
        val file = Files.createTempFile("prior-season", ".journal")
        try {
            val failure = FailedRun(ZERO, SEED, Stop.SOFT_LOCK, listOf(trace.journal, emptyList()), null)
            writeFailure(file, failure)
            val lines = Files.readAllLines(file)
            val header = lines.first()
            assertTrue("\"episode\":$TWO" in header && "\"seed\":$SEED" in header && "\"run\":$ZERO" in header)
            assertEquals(listOf(trace.journal), readEarlier(header, TWO))
            val studio = SimStudio(Fixtures.repoRoot())
            val frame = checkNotNull(studio.step("mini", TWO, lines))
            val opening = assertIs<ReplayResult.Finished>(Replayer.replay(next, carried, Journal()))
            assertTrue(frame.dump == Dump.world(opening.step.world))
            assertTrue(frame.dump != checkNotNull(studio.step("mini", TWO, emptyList())).dump)
            assertEquals(null, studio.step("mini", ONE, lines))
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun oneFailureIsWrittenAndNoRunCarriesAFaultForward() {
        val path = Files.createTempFile("campaign", ".journal")
        try {
            val broken =
                Campaign<Int, Int>(TWO) { _, episode, _, _, _ ->
                    assertEquals(ONE, episode)
                    RunTrace(listOf(TWO, THREE), FIVE, ExecutionCounts(BitSet(), emptyMap(), emptyMap()), Stop.FAULTED)
                }
            var files = ZERO
            val report =
                broken
                    .run(FAULT_RUNS, SEED, threads = FOUR) {
                        files++
                        assertEquals(ZERO, it.run)
                        Files.write(path, it.journal.map(Int::toString))
                    }.report
            assertEquals(FAULT_RUNS, report.failures.size)
            assertEquals(ONE, files)
            assertEquals(FIVE, Files.readAllLines(path).sumOf(String::toInt))
        } finally {
            Files.deleteIfExists(path)
        }
    }
}

private const val FAULT_RUNS = 10
private const val FIVE = 5
private const val FOUR = 4
private const val ONE = 1
private const val OPTIONS = 6
private const val RUNS = 400
private const val SEED = 7L
private const val THREE = 3
private const val TWO = 2
private const val ZERO = 0
private const val ONE_LONG = 1L
