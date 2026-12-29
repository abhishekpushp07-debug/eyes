package studio.sim

import studio.engine.world.SeasonState
import studio.panel.GroupCounts
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef

/**
 * Whom the audience suspects, for the writer: one line for each evening that ends with the question of the night. An
 * evening that too few answered has no line and is not named, and only those who answered are counted.
 */
internal class Beliefs(
    packs: List<EpisodePack>,
) {
    private val asked: Map<Int, Map<Int, InteractionDef>> =
        packs.associate { pack ->
            val questions = pack.interactions.withIndex().filter { it.value.tool == NIGHT }
            pack.header.episode to questions.associate { it.index to it.value }
        }

    /** One season for each player. */
    fun of(players: Collection<SeasonState>): Map<Int, GroupCounts<String>> =
        buildMap {
            for ((episode, questions) in asked) {
                val named = players.map { it.named(episode, questions) }.filter { it.isNotEmpty() }
                GroupCounts.over(named)?.let { put(episode, it) }
            }
        }

    fun lines(players: Collection<SeasonState>): List<String> =
        of(players).map { (episode, counts) ->
            val names = counts.answers.joinToString { "$it ${counts.of(it)}" }
            "Episode $episode: ${counts.players} answered. $names"
        }

    /** The writer may ask on several roads, and of these he comes by one. */
    private fun SeasonState.named(
        episode: Int,
        questions: Map<Int, InteractionDef>,
    ): Set<String> =
        results
            .getOrNull(episode.dec())
            ?.attempts
            .orEmpty()
            .mapNotNullTo(mutableSetOf()) { given ->
                given.settled?.let { questions[given.index]?.options?.getOrNull(it)?.label }
            }

    private companion object {
        const val NIGHT = "night"
    }
}
