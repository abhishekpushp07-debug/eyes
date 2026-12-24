package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.script.model.ir.EpisodePack

public sealed interface ReplayResult {
    public val step: Step

    public data class Finished(
        override val step: Step,
    ) : ReplayResult

    /** [step] is the last accepted state, immediately before the bad journal entry. */
    public data class Rejected(
        val index: Int,
        override val step: Step,
        val problems: PersistentList<Problem>,
    ) : ReplayResult
}

public object Replayer {
    public fun replay(
        pack: EpisodePack,
        start: World,
        journal: Journal,
    ): ReplayResult {
        var current = Vm.run(pack, start)
        for ((index, input) in journal.inputs.withIndex()) {
            when (val result = Vm.apply(pack, current.world, input)) {
                is Outcome.Ok -> current = result.value
                is Outcome.Err -> return ReplayResult.Rejected(index, current, result.problems.toPersistentList())
            }
        }
        return ReplayResult.Finished(current)
    }
}
