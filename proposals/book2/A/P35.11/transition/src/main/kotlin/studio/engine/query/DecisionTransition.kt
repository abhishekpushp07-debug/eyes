package studio.engine.query

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.session.Next
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Stored
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.engine.world.SeasonRow

/** One validated SeasonBoundary checkpoint. The writer withdraws selection before replacing any replay inputs. */
internal class DecisionTransition(
    private val checkpoint: Checkpoint,
    private val roster: SeasonRoster,
    private val selected: () -> Checkpoint?,
    private val replay: (Stored, Next.Episode) -> Evidence?,
) {
    /** The authenticated original replay supplies the journal and director evidence from the same run. */
    class Evidence(
        val source: Checkpoint,
        val route: DecisionReplay,
        val history: Iterable<SeasonRow>,
        val revealed: Set<Int>,
    )

    private var busy = false
    private var retired = false

    fun retire() {
        retired = true
    }

    private fun current(): Boolean {
        if (retired) return false
        if (selected() !== checkpoint) retired = true
        return !retired
    }

    fun decisions(episode: EpisodeKey): List<Decision> {
        if (busy || retired) return emptyList()
        busy = true
        try {
            if (!current()) return emptyList()
            val rows = checkpoint.decisions(episode) project@{ stored ->
                val previous = checkpoint.results.getOrNull(episode.episode - 2)
                val before = previous?.facts ?: SeasonFacts.start(roster).getOrNull() ?: return@project null
                val carry = previous?.result?.carry ?: Carry()
                // Match SeasonBoundary even when a restored legacy result retained patience.
                val opening = if (carry.patience.isEmpty()) carry else carry.copy(patience = persistentMapOf())
                val evidence = replay(stored, Next.Episode(episode, opening, before)) ?: return@project null
                if (!current() || evidence.source !== checkpoint || evidence.route.source !== stored) {
                    return@project null
                }
                val facts = before.afterEpisode(roster, evidence.history, evidence.revealed).getOrNull()
                if (facts != stored.facts || !current()) return@project null
                evidence.route
            }
            return if (current()) rows else emptyList()
        } finally {
            busy = false
        }
    }
}
