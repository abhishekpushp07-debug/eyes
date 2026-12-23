package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

/** Results are stored in finish order. Episode numbers are one-based. */
public data class SeasonState(
    val results: PersistentList<EpisodeResult> = persistentListOf(),
) {
    public fun record(result: EpisodeResult): SeasonState = SeasonState(results.adding(result))

    public fun carryFor(episode: Int): Carry {
        require(episode in FIRST..results.size.inc()) { "Missing previous episode result" }
        val previous = episode.dec()
        return if (episode == FIRST) Carry() else results[previous - FIRST].carry
    }

    private companion object {
        const val FIRST = 1
    }
}
