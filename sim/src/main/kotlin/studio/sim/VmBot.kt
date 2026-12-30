package studio.sim

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.Vocab
import studio.script.model.ir.EpisodePack
import java.util.BitSet

internal fun Bot.Companion.play(
    pack: EpisodePack,
    start: World,
    policy: Policy<Input>,
    rng: Rng,
    budget: Int = DEFAULT_BUDGET,
): RunTrace<World, Input> = VmRun(pack).play(start, policy, rng, budget)

/** Owns no mutable state between plays, but an [evening] is good for one. The observer receives the opening prefix as well as accepted steps. */
internal class VmRun(
    private val pack: EpisodePack,
    private val vocab: Vocab? = null,
    private val sources: List<MoveSource> = MoveSources.all,
    private val evening: Evening? = null,
    private val observe: (Step) -> Unit = {},
) {
    fun play(
        start: World,
        policy: Policy<Input>,
        rng: Rng,
        budget: Int = Bot.DEFAULT_BUDGET,
    ): RunTrace<World, Input> {
        val initial = Vm.run(pack, start)
        look(initial)
        val runner =
            Bot<Step, Input>(
                terminal = ::stop,
                valid = { step, seed -> VmMoves.valid(pack, step, seed, vocab, sources, evening?.hand) },
                apply = ::advance,
            )
        val run = runner.play(initial, policy, rng, budget)
        initial.visited.forEach { run.ops.set(it) }
        val execution = ExecutionCounts(run.ops, run.picks, run.counts)
        return RunTrace(run.journal, run.world.world, execution, run.stop)
    }

    private fun look(step: Step) {
        evening?.observe(step)
        observe(step)
    }

    private fun advance(
        step: Step,
        input: Input,
        executed: BitSet,
    ): Step? {
        val next = Vm.apply(pack, step.world, input).getOrNull() ?: return null
        if (next.world === step.world) return null
        next.visited.forEach { executed.set(it) }
        look(next)
        return next
    }

    private fun stop(step: Step): Stop? =
        when (step.block) {
            Block.Ended -> Stop.ENDED
            Block.Faulted -> Stop.FAULTED
            else -> null
        }
}
