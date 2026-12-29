package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId

/** Which flags can stand together, so that a check asks one world after the other and accuses none that cannot be. */
internal class FlagWorlds(
    private val input: SeasonInput,
    private val player: ContactId?,
) {
    private val packs = input.episodes.map { it.pack }

    /** Just before [at] is played, or when the season is over. Empty when there are too many roads to be sure. */
    fun of(
        flags: Set<FlagId>,
        at: Fact.Passed? = null,
    ): List<Set<FlagId>> {
        val me = player ?: return listOf(emptySet())
        val roads = Roads.of(packs, flags.map(Fact::Flagged) + listOfNotNull(at), me).getOrNull() ?: return emptyList()
        val ways = if (at == null) roads.end else roads.at(at)
        return ways
            .map { way ->
                way.facts
                    .filterIsInstance<Fact.Flagged>()
                    .map { it.flag }
                    .toSet()
            }.distinct()
    }
}

/** [flags] as they stand in this world, the way the writer types a condition. */
internal fun Set<FlagId>.named(flags: Set<FlagId>): FlagExpr =
    FlagExpr(flags.sortedBy { it.value }.map { FlagExpr.Term(it, negated = it !in this) })

/** Where it is missing, for the end of a sentence. Null when it is there in every world. */
internal fun Reach.lack(): String? =
    when (this) {
        Reach.Yes -> {
            null
        }

        Reach.No -> {
            ""
        }

        is Reach.Unless -> {
            flags?.let { " in the world $it" }
                ?: " in some worlds that no flag tells apart from the others"
        }
    }
