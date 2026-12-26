package studio.engine.vm

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.world.Status
import studio.engine.world.World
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
    ): ReplayResult = replay(pack, start, journal, null)

    internal fun replay(
        pack: EpisodePack,
        start: World,
        journal: Journal,
        accepted: ((Step) -> Unit)?,
    ): ReplayResult {
        // Without an observer only the last accepted step needs immutable copies of its events and visits.
        var current = Execution(pack, start)
        current.runRecorded()
        var published = accepted?.let { current.snapshot().also(it) }
        for ((index, input) in journal.inputs.withIndex()) {
            val next = Execution(pack, current.world)
            val error = next.runRecorded(input)
            if (error != null) {
                return ReplayResult.Rejected(index, published ?: current.snapshot(), error.problems.toPersistentList())
            }
            val step = accepted?.let { next.snapshot().also(it) }
            if (current.block == Block.Ended) {
                // Closing bookmarks update the carry without replacing the director's last reveal queue.
                current.world = next.world
                published = published?.copy(world = next.world)
            } else {
                current = next
                published = step
            }
        }
        return ReplayResult.Finished(published ?: current.snapshot())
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
