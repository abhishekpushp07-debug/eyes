package studio.engine.session

import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonRoster
import studio.engine.world.World

/** One authority per physical save. All restores and replacements for that slot share this monitor. */
internal class SeasonSlot(
    private val read: () -> Checkpoint,
    private val install: (Checkpoint) -> Unit,
) {
    private var owner: SeasonBoundary? = null
    private var occupied = false

    fun restore(
        count: Int,
        roster: SeasonRoster,
        selected: () -> SeasonBoundary?,
        pack: (EpisodeKey) -> SeasonFlow.Pack,
        opening: (Next.Episode) -> World,
    ): SeasonBoundary = exclusive {
        // Even an unsuccessful restore must retire the preceding generation.
        owner = null
        lateinit var writer: SeasonBoundary
        writer = BetweenEpisodes.restore(read(), count, roster, selected, pack, opening) { prior, updated ->
            exclusive {
                check(owner === writer) { "Superseded restore" }
                val saved = read()
                check(saved.selection == prior.selection && saved.revision == prior.revision &&
                    saved.current == prior.current && saved.results == prior.results) { "Save changed" }
                check(selected() === writer) { "Selection changed while reading save" }
                install(updated)
            }
        }
        owner = writer
        writer
    }

    // JVM monitors alone allow a callback to reenter the transaction.
    @Synchronized
    private fun <T> exclusive(block: () -> T): T {
        check(!occupied) { "Reentrant save" }
        occupied = true
        try {
            return block()
        } finally {
            occupied = false
        }
    }
}
