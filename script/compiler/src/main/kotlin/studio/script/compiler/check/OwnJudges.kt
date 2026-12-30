package studio.script.compiler.check

import studio.script.compiler.film.opens
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.story.Sittings
import studio.script.model.story.question

/**
 * The questions whose proof is judged by a rule of their own. It knows more than [FairPlay], such as how many papers a
 * ground wants or how long a table stays open, so [FairPlay] leaves them to it. A new rule of that kind adds its line here.
 */
internal object OwnJudges {
    private val judges =
        listOf<LoweredEpisode.() -> List<Int>>(
            // FilmArrival
            {
                pack.ops.indices
                    .filter { opens(it) != null }
                    .mapNotNull { (pack.ops[it] as? Op.Ask)?.interaction }
            },
            // CaseRules
            { pack.interactions.indices.filter { pack.interactions[it].isCase() } },
            // SittingCheck, by EveryRoad. A question of the room without papers is one like any other.
            {
                val sittings = tables.of(Sittings.TABLE)?.value.orEmpty()
                sittings.values.flatMap { it.moves }.mapNotNull(pack::question).filter { ask ->
                    pack.interactions[ask].options.any { it.papers().isNotEmpty() }
                }
            },
        )

    /** The numbers of those questions in the pack. */
    fun of(episode: LoweredEpisode): Set<Int> = judges.flatMapTo(mutableSetOf()) { it(episode) }
}
