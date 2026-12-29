package studio.engine.session

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Finish
import studio.engine.session.SeasonFlow.Stored
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.engine.world.SeasonRow
import studio.engine.world.World
import studio.kernel.Outcome

/** Book 2 policy for one selected writer. Keep old results intact when restoring a checkpoint. */
internal class SeasonBoundary(
    initial: Checkpoint,
    episodeCount: Int,
    private val roster: SeasonRoster,
    pack: (EpisodeKey) -> SeasonFlow.Pack,
    opening: (Next.Episode) -> World,
    replace: (Checkpoint, Checkpoint) -> Unit,
) {
    private val flow = SeasonFlow(initial, episodeCount, pack, { opening(it.forOpening()) }, replace)
    private var finishing = false
    val checkpoint: Checkpoint get() = flow.checkpoint

    /** The ending lock supplies a compact result and director evidence from the same active checkpoint. */
    fun finish(
        source: Checkpoint,
        key: EpisodeKey,
        result: EpisodeResult,
        history: Iterable<SeasonRow>,
        revealed: Set<Int>,
    ): Outcome<Next> {
        check(!finishing)
        require(source === checkpoint && source.current?.key == key)
        // Traversal can call back into the session before SeasonFlow enters its own write guard.
        finishing = true
        try {
            val prior = source.results.lastOrNull()?.facts?.let { Outcome.Ok(it) } ?: SeasonFacts.start(roster)
            return prior.flatMap { it.afterEpisode(roster, history, revealed) }.map { facts ->
                val carry = result.carry.withoutPatience()
                val compact = if (carry === result.carry) result else result.copy(carry = carry)
                flow.finish(Finish(source, Stored(key, compact, facts)))
            }
        } finally {
            finishing = false
        }
    }

    fun next(): Next = when (val candidate = flow.next()) {
        is Next.Episode -> candidate.forOpening()
        is Next.None -> candidate
    }

    fun handover(): EpisodeHandover = flow.handover()

    fun start(observed: Checkpoint, key: EpisodeKey): World? =
        if (observed === checkpoint) flow.start(key) else null

    // A legacy result may still contain patience when resetEachEpisode was false.
    private fun Next.Episode.forOpening(): Next.Episode =
        if (carry.patience.isEmpty()) this else copy(carry = carry.withoutPatience())

    private fun Carry.withoutPatience(): Carry =
        if (patience.isEmpty()) this else copy(patience = persistentMapOf())
}
