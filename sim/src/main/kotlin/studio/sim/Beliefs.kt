package studio.sim

import studio.engine.world.EpisodeResult
import studio.panel.GroupCounts
import studio.script.model.ir.EpisodePack

/**
 * Whom the audience suspects at the end of one evening, for the writer. When too few answered there is no line, and only
 * those who answered are counted.
 */
internal class Beliefs(
    pack: EpisodePack,
) {
    private val questions = pack.interactions.withIndex().filter { it.value.tool == NIGHT }
    private val named = mutableListOf<Set<String>>()

    /** The writer may ask on several roads, and of these a player comes by one. */
    fun record(player: EpisodeResult?) {
        val names =
            questions.flatMap { (index, question) ->
                val given = player?.attempts.orEmpty().filter { it.index == index }
                given.mapNotNull { answer -> answer.settled?.let(question.options::getOrNull)?.label }
            }
        if (names.isNotEmpty()) named.add(names.toSet())
    }

    fun line(): String? {
        val counts = GroupCounts.over(named) ?: return null
        return "${counts.players} answered. ${counts.answers.joinToString { "$it ${counts.of(it)}" }}"
    }

    private companion object {
        const val NIGHT = "night"
    }
}
