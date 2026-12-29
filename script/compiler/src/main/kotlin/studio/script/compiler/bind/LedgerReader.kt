package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.FactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.LedgerBook.End
import studio.script.compiler.bind.LedgerBook.Subject
import studio.script.compiler.bind.LedgerBook.Who
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.Cast
import studio.script.model.story.Held

/** Reads `book/ledger.toml` in one pass. It knows people, lines and files by name, but no ops and no page. */
internal class LedgerReader(
    source: TomlSource,
    cast: Cast,
    season: SeasonTree,
) : BookReader(BookRows(source, FILE, WORDS.keys), cast, season, CODE) {
    fun read(): Outcome<LedgerBook> {
        val told = mutableListOf<LedgerBook.Line>()
        val acts = mutableListOf<LedgerBook.Line>()
        val facts =
            rows(FACT) {
                val fact = LedgerBook.Fact(FactId(name()), need("is"), yes("false"), ref)
                places(TOLD).mapTo(told) { LedgerBook.Line(fact.id, it, null, ref) }
                places(ACTS).mapTo(acts) { LedgerBook.Line(fact.id, it, null, ref) }
                fact
            }
        val known = mutableSetOf<FactId>()
        for (fact in facts.filterNot { known.add(it.id) }) {
            book.problems.add(invalid(fact.ref, "Two facts are called '${fact.id}'", ProblemCode.BIND_DUPLICATE_KEY))
        }
        told += rows(TOLD) { line("to", known) }
        acts += rows(ACTS) { line("who", known) }
        val holds =
            rows(HELD) { hold(Subject(false, need("thing"))) } + rows(WATCHED) { hold(Subject(true, need("place"))) }
        return finish(LedgerBook(facts, told, acts, rows(PAPER) { paper() }, holds))
    }

    private fun <T : Any> rows(
        kind: String,
        read: BookRow.() -> T,
    ): List<T> = book.rows(kind, WORDS.getValue(kind), read)

    private fun BookRow.line(
        people: String,
        known: Set<FactId>,
    ): LedgerBook.Line {
        val fact = FactId(need(FACT))
        if (fact !in known) fault(FACT, "There is no [[fact]] '$fact'", CODE)
        return LedgerBook.Line(fact, place("at"), people(people), ref)
    }

    private fun BookRow.paper(): LedgerBook.Paper {
        val place = one("place", "thing")
        val subject = Subject(place, need(if (place) "place" else "thing"))
        val who = if (one("by", "who")) Who.Always(person("by")) else Who.In(column("who"))
        val end = if (one(COVERS, "until")) End.After(whole(COVERS)) else End.In(column("until"))
        return LedgerBook.Paper(AssetId(need("file")), subject, who, end, wholes("forged"), condition(), ref)
    }

    /** True for [first], false for [second]. Both or neither says nothing. */
    private fun BookRow.one(
        first: String,
        second: String,
    ): Boolean =
        (first in this).also {
            if (it == second in this) fault(second, "Write either $first or $second", CODE)
        }

    private fun BookRow.column(key: String): Int {
        val raw = need(key)
        if (raw == "text") return LedgerBook.TEXT
        return raw.removeSurrounding("cell(", ")").toIntOrNull()?.takeIf { it > LedgerBook.TEXT }
            ?: fault(key, "Write text or cell(1), the first column after it")
    }

    private fun BookRow.hold(subject: Subject): LedgerBook.Hold {
        val from = time("from")
        val until = if ("until" in this) time("until") else null
        if (until != null && until <= from) fault("until", "It ends before it begins", CODE)
        return LedgerBook.Hold(subject, Held(subject.name, person("by"), from, until, condition()), ref)
    }

    private fun BookRow.time(key: String): StoryInstant {
        val raw = need(key)
        val date = StoryDate.parse(raw.substringBeforeLast(' ')).getOrNull()
        val clock = StoryClock.parse(raw.substringAfterLast(' ')).getOrNull()
        if (date == null || clock == null) fault(key, "Write a time as 9 Nov 2028 06:10")
        return StoryInstant(date, clock)
    }

    internal companion object {
        const val FILE = "book/ledger.toml"
        private const val FACT = "fact"
        private const val TOLD = "told"
        private const val ACTS = "acts"
        private const val HELD = "held"
        private const val WATCHED = "watched"
        private const val PAPER = "paper"
        private const val COVERS = "covers"
        private val CODE = ProblemCode.BIND_FACT_INVALID
        private val WORDS =
            mapOf(
                FACT to setOf("id", "is", "false", TOLD, ACTS),
                TOLD to setOf(FACT, "at", "to"),
                ACTS to setOf(FACT, "at", "who"),
                PAPER to setOf("file", "thing", "place", "who", "by", "until", COVERS, "forged", "given"),
                HELD to setOf("thing", "by", "from", "until", "given"),
                WATCHED to setOf("place", "by", "from", "until", "given"),
            )
    }
}
