package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.check.Compositions
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTarget.Companion.STRUCK
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.Target
import studio.script.model.nearestKey
import studio.script.model.story.Statement

/**
 * What the answers to a written page ask of it: `clauses(needs(knew), bars(monday), most(3))`. A name is a sentence, or a
 * tag for every sentence that says it, the retired ones too: a page signed before has to meet the same answer again.
 */
internal class ClauseTargets(
    private val form: Statement,
    private val ref: SourceRef,
) {
    private val inOrder = form.kind != Statement.Kind.REPLY

    private class Asked(
        val raw: String,
        val terms: ClauseTerms,
        /** The page itself, when the writer named its lines and nothing else. */
        val lines: List<String> = emptyList(),
    )

    fun resolve(options: Map<Int, OptionBinding>): Outcome<Map<Int, List<Target>>> {
        val read = options.toSortedMap().mapValues { (_, option) -> option.targets.map { asked(it.trim()) } }
        val problems = read.values.flatten().flatMap { it.problemsOrEmpty() }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val asked = read.mapValues { (_, option) -> option.mapNotNull { it.getOrNull() } }
        val pages = Compositions(form, asked.values.flatten().flatMap { it.terms.struck() })
        pages.fault?.let { return fault(it) }
        val earlier = mutableListOf<ClauseTerms>()
        val targets =
            asked.mapValues { (_, option) ->
                val found = option.map { it.example(pages, earlier) ?: return fault(pages.unfit(it)) }
                earlier.addAll(option.map { it.terms })
                found
            }
        return Outcome.Ok(targets)
    }

    /** The shortest page that gets this answer, for whoever answers from the list of options and for the robot. */
    private fun Asked.example(
        pages: Compositions,
        earlier: List<ClauseTerms>,
    ): Target? {
        val fitting = pages.pages.filter(terms::allows)
        val page = fitting.firstOrNull { page -> earlier.none { it.allows(page) } } ?: fitting.firstOrNull()
        // A statement reads in the order of the form, and a reply as somebody put it.
        return page?.let { ClauseTarget(if (inOrder) it else it.sortedBy(lines::indexOf), terms) }
    }

    private fun Compositions.unfit(asked: Asked): String {
        val close = written.firstOrNull(asked.terms::allows)
        val rule =
            close?.let(::refusing)
                ?: return "${asked.raw}: no page has all of this. Sentences of one slot shut each other out"
        return "${asked.raw}: the form itself refuses every such page with \"${rule.why}\", this one too:\n${reads(
            close,
        )}"
    }

    private fun asked(raw: String): Outcome<Asked> {
        val closed = raw.endsWith(')') && raw.count { it == '(' } == raw.count { it == ')' }
        if (!raw.startsWith(CLAUSES) || !closed) return fault("$raw is no page. Write it like $EXAMPLE")
        val parts =
            raw
                .removePrefix(CLAUSES)
                .removeSuffix(")")
                .splitAt(',')
                .filter { it.isNotEmpty() }
        val terms = parts.filter { it.endsWith(')') }
        if (terms.isEmpty()) return exactly(raw, parts)
        if (terms.size <
            parts.size
        ) {
            return fault("$raw: name either the lines of one page or what a page needs, like $EXAMPLE")
        }
        val read = terms.map(::term)
        val problems = read.flatMap { it.problemsOrEmpty() }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        return Outcome.Ok(Asked(raw, read.mapNotNull { it.getOrNull() }.fold(ClauseTerms(), ::both)))
    }

    /** `clauses(came, ~alone)`: these lines stand on the page and no others. In what order he wrote them does not count. */
    private fun exactly(
        raw: String,
        lines: List<String>,
    ): Outcome<Asked> {
        if (lines.isEmpty()) return Outcome.Ok(Asked(raw, ClauseTerms()))
        val named = lines.map(::named)
        val problems = named.flatMap { it.problemsOrEmpty() }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val terms = ClauseTerms(named.map { it.getOrNull().orEmpty() }, most = lines.count { !it.startsWith(STRUCK) })
        return Outcome.Ok(Asked(raw, terms, lines))
    }

    private fun term(raw: String): Outcome<ClauseTerms> {
        val word = raw.substringBefore('(')
        val inside = raw.substringAfter('(').removeSuffix(")")
        val number = inside.trim().toIntOrNull()
        return when {
            word == "needs" -> names(inside).map { ClauseTerms(needs = listOf(it)) }
            word == "bars" -> names(inside).map { ClauseTerms(bars = it) }
            word == "least" && number != null -> Outcome.Ok(ClauseTerms(least = number))
            word == "most" && number != null -> Outcome.Ok(ClauseTerms(most = number))
            else -> fault("Unknown or malformed $raw. A page is asked for like $EXAMPLE")
        }
    }

    private fun both(
        one: ClauseTerms,
        other: ClauseTerms,
    ) = ClauseTerms(one.needs + other.needs, one.bars + other.bars, other.least ?: one.least, other.most ?: one.most)

    private fun names(inside: String): Outcome<List<String>> {
        val named = inside.splitAt(',').map(::named)
        val problems = named.flatMap { it.problemsOrEmpty() }
        return if (problems.isEmpty()) {
            Outcome.Ok(
                named
                    .flatMap {
                        it.getOrNull().orEmpty()
                    }.distinct(),
            )
        } else {
            Outcome.Err(problems)
        }
    }

    private fun named(token: String): Outcome<List<String>> {
        val name = token.removePrefix(STRUCK)
        val saying = form.clauses.filter { name in it.says }
        val sentence = form.clauses.filter { it.id == name }
        val known = form.clauses.flatMap { it.says + it.id }.toSet()
        return when {
            name != token && !form.pen -> {
                fault("$token: nothing is struck out on this form. Write pen = true at it")
            }

            sentence.isNotEmpty() && saying.isNotEmpty() && saying != sentence -> {
                fault("$name is a sentence and also what ${saying.joinToString { it.id }} say. Rename one of the two")
            }

            sentence.isEmpty() && saying.isEmpty() -> {
                fault(
                    "No sentence of this form is called $name and none says it. Did you mean ${nearestKey(
                        name,
                        known,
                    )}?",
                )
            }

            else -> {
                Outcome.Ok((sentence + saying).map { token.removeSuffix(name) + it.id }.distinct())
            }
        }
    }

    private fun fault(text: String) = Outcome.Err(listOf(invalid(ref, text, ProblemCode.BIND_CLAUSE_INVALID)))

    private companion object {
        const val EXAMPLE = "clauses(needs(came, called), bars(~alone), most(3))"
    }
}

/** The lines struck out that these terms look for. */
internal fun ClauseTerms.struck(): List<String> = (needs.flatten() + bars).filter { it.startsWith(STRUCK) }

internal const val CLAUSES = "clauses("
