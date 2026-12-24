package studio.sim

import org.junit.Test
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.util.BitSet
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class SaveFuzzTest {
    @Test
    fun randomizedSaveBoundariesPreserveTheSeededCampaign() {
        val mini = LocalSimulation.mini
        val short = SavingCampaign(mini)
        val first = SavingCampaign(LocalSimulation.reference)
        short.run(mini.episodes.size)
        first.run(ONE)
        val samples = short.blocks + first.blocks
        val retries = short.reloads + first.reloads
        System.out.appendLine(
            "Twin seeds $RUNS, mini ${short.reloads}/${short.blocks}, first episode ${first.reloads}/${first.blocks}",
        )
        System.out.appendLine("Mean reloads per mini run ${short.reloads.toDouble() / RUNS}")
        System.out.appendLine("Mean reloads per first episode run ${first.reloads.toDouble() / RUNS}")
        System.out.appendLine("Mean reloads per paired seed ${retries.toDouble() / RUNS}")
        assertTrue(short.reloads > ZERO && first.reloads > ZERO)
        assertTrue(retries.toDouble() / samples in MIN_RATE..MAX_RATE)
    }
}

/** The campaign passes its actual carried result forward. The policy never sees the interruption RNG. */
private class SavingCampaign(
    private val data: CompiledInputs,
) {
    var blocks = ZERO
        private set
    var reloads = ZERO
        private set

    fun run(episodes: Int) {
        val campaign =
            Campaign<World, Input>(episodes) { _, episode, previous, policy, rng ->
                play(episode, previous, policy, rng)
            }
        val report = campaign.run(RUNS, SEED, threads = ONE).report
        assertTrue(report.failures.isEmpty())
        report.stops.forEach { assertEquals(RUNS, it[Stop.ENDED]) }
    }

    private fun play(
        episode: Int,
        previous: World?,
        policy: Policy<Input>,
        rng: Rng,
    ): RunTrace<World, Input> {
        val pack = data.episodes[episode.dec()]
        val carry = previous?.result?.carry ?: Carry()
        val seed = rng.fork("world").state
        val start = World.start(data.title, pack, carry, seed)
        val control = VmRun(pack, data.title.manifest.vocab).play(start, policy, rng)
        val trial = InterruptedRun(data.title, pack, carry, seed)
        val resumed = trial.play(start, policy, rng)
        assertEquals(Stop.ENDED, control.stop)
        assertEquals(control.journal, resumed.journal)
        assertEquals(resumed.journal.size, trial.blocks, "Seed ${rng.state}, episode $episode")
        assertEquals(
            WorldHash.of(control.world),
            WorldHash.of(resumed.world.world),
            "Seed ${rng.state}, episode $episode",
        )
        blocks += trial.blocks
        reloads += trial.reloads
        return RunTrace(
            resumed.journal,
            resumed.world.world,
            ExecutionCounts(resumed.ops, resumed.picks, resumed.counts),
            resumed.stop,
        )
    }
}

private class InterruptedRun(
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val carry: Carry,
    private val seed: Long,
) {
    private var draws = Rng(seed).fork("interruptions")
    private var journal = Journal()
    var blocks = ZERO
        private set
    var reloads = ZERO
        private set

    fun play(
        start: World,
        policy: Policy<Input>,
        rng: Rng,
    ): RunTrace<Step, Input> {
        val robot =
            Bot<Step, Input>(
                terminal = ::terminal,
                valid = { step, draw -> VmMoves.valid(pack, step, draw, title.manifest.vocab) },
                apply = ::next,
            )
        return robot.play(checkpoint(Vm.run(pack, start)), policy, rng)
    }

    private fun terminal(step: Step): Stop? =
        when (step.block) {
            Block.Ended -> Stop.ENDED
            Block.Faulted -> Stop.FAULTED
            else -> null
        }

    private fun next(
        before: Step,
        input: Input,
        executed: BitSet,
    ): Step {
        val after = assertNotNull(Vm.apply(pack, before.world, input).getOrNull())
        journal = journal.append(input, before.world, after)
        after.visited.forEach { executed.set(it) }
        return checkpoint(after)
    }

    private fun checkpoint(step: Step): Step {
        if (terminal(step) != null) return step
        blocks++
        val (sample, next) = draws.nextInt(ONE_IN)
        draws = next
        if (sample != ZERO) return step
        val before = WorldHash.of(step.world)
        val current =
            CurrentEpisode(
                step.world.episode,
                pack.header.contentHash,
                pack.header.structureHash,
                carry,
                seed,
                journal,
                DirectorSnapshot(revealed = step.world.seq, completedEmits = step.emits.size),
                opIndex = step.world.cursor.pc,
                totalOps = pack.ops.size,
            )
        val bytes = SaveCodec.encode(SaveFile(title.manifest.id, title.manifest.version, current = current))
        val decoded = assertNotNull(SaveCodec.decode(bytes).getOrNull()?.current)
        val start = World.start(title, pack, decoded.carry, decoded.seed)
        journal = decoded.journal
        val replay = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal))
        assertEquals(decoded.director.revealed, replay.step.world.seq)
        assertEquals(before, WorldHash.of(replay.step.world), "Seed $seed, block $blocks")
        reloads++
        return replay.step
    }
}

private const val RUNS = 1_000
private const val ZERO = 0
private const val ONE = 1
private const val SEED = 11_016L
private const val ONE_IN = 20
private const val MIN_RATE = 0.045
private const val MAX_RATE = 0.055
