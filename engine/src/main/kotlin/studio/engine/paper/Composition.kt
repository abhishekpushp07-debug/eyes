package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTarget.Companion.STRUCK
import studio.script.model.story.Clause
import studio.script.model.story.ClauseRule
import studio.script.model.story.Statement

/**
 * A page while he writes it. [picked] holds clause ids in the order of writing, a struck line begins with `~`.
 * The first [dry] of them were written before the page was opened: with a pen they can only be struck.
 */
public class Composition private constructor(
    internal val statement: Statement,
    internal val picked: PersistentList<String>,
    private val dry: Int,
) {
    /** One line of the form: the sentences that could stand there, and the clause that does. */
    public class Place internal constructor(
        public val sentences: PersistentList<Sentence>,
        public val standing: Int?,
    )

    public class Sentence internal constructor(
        public val clause: Int,
        public val text: String,
    )

    public class Line internal constructor(
        public val place: Int,
        public val text: String,
        public val struck: Boolean,
    )

    /** Why the paper cannot be signed yet, beside the place it means. */
    public class Missing internal constructor(
        public val why: String,
        public val place: Int?,
    )

    private val clauses = statement.clauses
    private val tokens = picked.map { Token(statement.clause(it), it.startsWith(STRUCK)) }
    private val onPage = tokens.map { it.clause }

    /** A retired sentence still holds its place in the order, or a page signed before would read in another one. */
    private val slots =
        clauses.indices
            .groupBy { index -> clauses[index].run { slot to id.takeIf { slot == null } } }
            .values
            .map { place -> place.filter { !clauses[it].retired || it in onPage } }
            .filter { it.isNotEmpty() }
    private val standing = tokens.filterNot { it.struck }.map { it.clause }
    private val inPlace get() = slots.flatMap { slot -> tokens.filter { it.clause in slot } }
    private val ordered = if (statement.kind == Statement.Kind.REPLY) tokens else inPlace

    public val places: PersistentList<Place> =
        slots
            .map { slot ->
                Place(slot.map { Sentence(it, clauses[it].text) }.toPersistentList(), slot.find { it in standing })
            }.toPersistentList()

    /** The page as it reads. */
    public val lines: PersistentList<Line> =
        ordered.map { Line(placeOf(it.clause), clauses[it.clause].text, it.struck) }.toPersistentList()

    public val missing: PersistentList<Missing> = statement.rules.mapNotNull(::missing).toPersistentList()

    /** The same page with its tags, for the signed paper. */
    internal val written: List<Pair<Clause, Boolean>> get() = ordered.map { clauses[it.clause] to it.struck }

    internal val answer: ClauseTarget get() = ClauseTarget(picked)

    public fun write(clause: Int): Composition {
        if (clause !in clauses.indices || clause in standing) return this
        return takeBack(placeOf(clause)).run { Composition(statement, picked.adding(clauses[clause].id), dry) }
    }

    /** A pen can be lifted from the line it has just written. Every other line stays, struck; twice struck is struck once. */
    public fun takeBack(place: Int): Composition {
        val clause = places.getOrNull(place)?.standing ?: return this
        val id = clauses[clause].id
        val index = picked.lastIndexOf(id)
        val wet = index == picked.lastIndex && index >= dry
        val next = picked.removingAt(index)
        if (!statement.pen || wet || STRUCK + id in picked) {
            return Composition(statement, next, if (index < dry) dry.dec() else dry)
        }
        return Composition(statement, next.addingAt(index, STRUCK + id), dry)
    }

    private fun struck(token: String) = if (statement.pen) Composition(statement, picked.adding(token), dry) else this

    private fun placeOf(clause: Int): Int = slots.indexOfFirst { clause in it }

    /** The place of the line he wrote last of those that break the rule, else the first where one could stand that keeps it. */
    private fun missing(rule: ClauseRule): Missing? {
        if (rule.keeps(standing.map(clauses::get))) return null
        val meant = { clause: Clause -> clause.says.any(rule.tags::contains) }
        val clause = standing.findLast { meant(clauses[it]) } ?: clauses.indexOfFirst { meant(it) && !it.retired }
        return Missing(rule.why, placeOf(clause).takeIf { it in slots.indices })
    }

    private class Token(
        val clause: Int,
        val struck: Boolean,
    )

    internal companion object {
        private const val NONE = 0

        /** A page as it was written. What the table no longer knows, or knows only once, is left out. */
        fun of(
            statement: Statement,
            picked: List<String> = emptyList(),
        ): Composition {
            var page = Composition(statement, persistentListOf(), dry = NONE)
            for (token in picked.distinct()) {
                val index = statement.clause(token)
                if (index !in statement.clauses.indices) continue
                page = if (token.startsWith(STRUCK)) page.struck(token) else page.write(index)
            }
            return Composition(statement, page.picked, page.picked.size)
        }

        /** A page he has not signed yet: a retired sentence is no longer to be had. */
        fun draft(
            statement: Statement,
            picked: List<String>,
        ): Composition =
            of(
                statement,
                picked.filterNot {
                    statement.clauses.getOrNull(statement.clause(it))?.retired ==
                        true
                },
            )

        private fun Statement.clause(token: String) = clauses.indexOfFirst { it.id == token.removePrefix(STRUCK) }
    }
}
