package studio.script.compiler.bind

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.Cast

/** What the files in `book/` have in common: their words stand for people, places of the season and conditions. */
internal abstract class BookReader(
    protected val book: BookRows,
    protected val cast: Cast,
    protected val season: SeasonTree,
    private val code: ProblemCode,
) {
    protected fun <T : Any> finish(value: T): Outcome<T> =
        if (book.problems.isEmpty()) Outcome.Ok(value) else Outcome.Err(book.problems.toList())

    protected fun BookRow.name(): String =
        need("id").also { if (!NAME.matches(it)) fault("id", "Use small letters, digits and hyphens") }

    protected fun BookRow.place(key: String): SeasonPoint = place(key, need(key))

    protected fun BookRow.places(key: String): List<SeasonPoint> =
        if (key in this) list(key).map { place(key, it) } else emptyList()

    protected fun BookRow.person(key: String): ContactId = person(key, need(key))

    protected fun BookRow.people(key: String): Set<ContactId> = list(key).mapTo(mutableSetOf()) { person(key, it) }

    protected fun BookRow.condition(): FlagExpr? {
        if ("given" !in this) return null
        val expr = FlagExpr.parse(need("given")).getOrNull() ?: fault("given", "Write a condition like CUT or -CUT")
        val strange = expr.flags - season.flags.flags.keys
        if (strange.isNotEmpty()) fault("given", "No answer sets ${strange.first()}", code)
        return expr
    }

    private fun BookRow.place(
        key: String,
        raw: String,
    ): SeasonPoint = take(season.point(raw, ref(key), code))

    private fun BookRow.person(
        key: String,
        id: String,
    ): ContactId = cast.contacts.find { it.id.value == id }?.id ?: fault(key, "Nobody in the cast is '$id'", code)

    private companion object {
        val NAME = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
    }
}
