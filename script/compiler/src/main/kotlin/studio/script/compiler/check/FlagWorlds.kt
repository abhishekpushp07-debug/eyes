package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome

/** Which flags can stand together, so that a check asks one world after the other and accuses none that cannot be. */
internal class FlagWorlds(
    private val input: SeasonInput,
    private val player: ContactId?,
) {
    private val packs = input.episodes.map { it.pack }

    /** Just before [at] is played, or when the season is over. An error when there are too many roads to be sure. */
    fun of(
        flags: Set<FlagId>,
        at: Fact.Passed? = null,
    ): Outcome<List<Set<FlagId>>> {
        if (player == null || (flags.isEmpty() && at == null)) return Outcome.Ok(listOf(emptySet()))
        return Roads.of(packs, flags.map(Fact::Flagged) + listOfNotNull(at), player).map { roads ->
            val ways = if (at == null) roads.end else roads.at(at)
            ways.map { it.flags() }.distinct()
        }
    }

    private fun Road.flags(): Set<FlagId> = facts.filterIsInstance<Fact.Flagged>().map { it.flag }.toSet()
}

/** [flags] as they stand in this world, the way the writer types a condition. */
internal fun Set<FlagId>.named(flags: Set<FlagId>): FlagExpr =
    FlagExpr(flags.sortedBy { it.value }.map { FlagExpr.Term(it, negated = it !in this) })

/** Where it is missing, for the end of a sentence. Null when it is there in every world, or when nobody can say. */
internal fun Reach.lack(): String? =
    when (this) {
        Reach.Yes, Reach.Unknown -> {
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
