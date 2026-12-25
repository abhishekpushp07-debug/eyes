package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.world.Status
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
    ): ReplayResult = replay(pack, start, journal) {}

    internal fun replay(
        pack: EpisodePack,
        start: World,
        journal: Journal,
        accepted: (Step) -> Unit,
    ): ReplayResult {
        var current = Vm.run(pack, start).also(accepted)
        for ((index, input) in journal.inputs.withIndex()) {
            when (val result = Vm.applyRecorded(pack, current.world, input)) {
                is Outcome.Ok -> {
                    // Closing bookmarks update the carry without replacing the director's last reveal queue.
                    val next = result.value.also(accepted)
                    current = if (current.block == Block.Ended) current.copy(world = next.world) else next
                }

                is Outcome.Err -> {
                    return ReplayResult.Rejected(index, current, result.problems.toPersistentList())
                }
            }
        }
        return ReplayResult.Finished(current)
    }
}

/** A closed episode has no director. Reuse one private accumulator and discard every failed route. */
internal fun Replayer.history(
    pack: EpisodePack,
    start: World,
    journal: Journal,
): World? {
    val run = Execution(pack, start, publish = false)
    return try {
        run.drive()
        for (input in journal.inputs) {
            if (run.world.status != Status.RUNNING && !run.world.endingBookmark(input)) return null
            run.block = null
            run.origin = null
            run.emits.clear()
            run.visited.clear()
            if (run.accept(input) != null) return null
            run.drive()
        }
        run.world.takeIf { it.status == Status.ENDED }
    } catch (_: RuntimeException) {
        null
    }
}
