package studio.engine.session

import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonRoster
import studio.engine.world.World

/** One hub publication. Only [handover] crosses to the UI. The selected writer serializes refresh and start. */
internal class BetweenEpisodes private constructor(
    private val source: Checkpoint,
    private var owner: SeasonBoundary?,
    val handover: EpisodeHandover,
) {
    fun retire() {
        owner = null
    }

    /** Consume even a denied attempt. A changed pack or restored session needs a new observation. */
    fun start(selected: SeasonBoundary?): World? {
        val writer = owner ?: return null
        retire()
        if (writer !== selected) return null
        val target = handover as? EpisodeHandover.Available ?: return null
        return writer.start(source, target.key)
    }

    companion object {
        /** A pack or opening callback may change selection before SeasonFlow reaches its write. */
        fun restore(
            source: Checkpoint,
            count: Int,
            roster: SeasonRoster,
            selected: () -> SeasonBoundary?,
            pack: (EpisodeKey) -> SeasonFlow.Pack,
            opening: (Next.Episode) -> World,
            replace: (Checkpoint, Checkpoint) -> Unit,
        ): SeasonBoundary {
            require(source.between)
            lateinit var writer: SeasonBoundary
            writer = SeasonBoundary(source, count, roster, pack, opening) { prior, updated ->
                check(selected() === writer) { "Selection changed before commit" }
                replace(prior, updated)
            }
            return writer
        }

        fun observe(selected: () -> SeasonBoundary?): BetweenEpisodes? {
            val writer = selected() ?: return null
            val source = writer.checkpoint
            if (!source.between) return null
            val decision = writer.handover()
            // A pack lookup can replace the selected session with an equivalent-looking restore.
            if (selected() !== writer || writer.checkpoint !== source) return null
            return BetweenEpisodes(source, writer, decision)
        }
    }
}
