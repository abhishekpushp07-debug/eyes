package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable
import studio.engine.save.SavedList

/** Results are stored in finish order. Episode numbers are one-based. */
@Serializable
public data class SeasonState(
    @Serializable(with = SavedList::class)
    val results: PersistentList<EpisodeResult> = persistentListOf(),
) {
    public fun record(result: EpisodeResult): SeasonState = SeasonState(results.adding(result))

    public fun carryFor(episode: Int): Carry {
        require(episode in FIRST..results.size.inc()) { "Missing previous episode result" }
        val previous = episode.dec()
        return if (episode == FIRST) Carry() else results[previous - FIRST].carry
    }

    public companion object {
        private const val FIRST = 1
    }
}
