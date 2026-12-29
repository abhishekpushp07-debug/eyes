package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Grounds
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** One case as it stands in the binding file: `against(sentence, grounds(a | b, c))`, the sentence only if he chooses it. */
private class CaseText(
    val option: Int,
    val sentence: String?,
    val head: String,
    val parts: List<String>,
) {
    val lacks: Boolean get() = head == LACKS

    override fun toString(): String = "$head(${parts.joinToString()})"
}

/**
 * Reads what a case stands on. Commas part the grounds, `|` parts the papers that can hold one of them, `2 of (a | b | c)`
 * asks for two of the three. `lacks(2)` is the right case of the same question while nothing holds its second ground,
 * `grounds(*)` takes whatever he lays. [paper] reads one paper.
 */
internal class GroundsBinding(
    private val choice: InteractionBinding,
    private val paper: (String) -> Target?,
) {
    private val problems = mutableListOf<Problem>()
    private val cases =
        choice.options.toSortedMap().flatMap { (index, option) ->
            option.targets.mapNotNull { read(index, it) }
        }
    private val right = cases.filter { !it.lacks && option(it).result == OptionResult.RIGHT }

    fun resolve(): Outcome<Map<Int, List<Target>>> {
        val sentences = cases.filterNot { it.lacks }.map { it.sentence }
        if (cases.isNotEmpty() && right.isEmpty()) {
            problem("No right option of this question stands on grounds(...), so nobody can make the case.")
        } else if (null in sentences && sentences.any { it != null }) {
            problem("Either every option of this question names a sentence with against(...), or none does.")
        }
        val targets = cases.mapNotNull { case -> target(case)?.let { case to it } }
        for (same in targets.groupBy { it.second }.values.map { some -> some.map { it.first } }) {
            val labels = same.map { "\"${option(it).label}\"" }.distinct()
            if (labels.size >
                ONE
            ) {
                problem(
                    "${same.first()} stands twice, on ${labels.joinToString(
                        " and ",
                    )}. Only the first would ever speak.",
                )
            }
        }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        return Outcome.Ok(targets.groupBy({ it.first.option }) { it.second }.mapValues { it.value.distinct() })
    }

    private fun option(case: CaseText): Option = choice.item.options[case.option]

    private fun problem(text: String): Nothing? {
        problems.add(invalid(choice.block.ref, text, ProblemCode.BIND_CASE_INVALID))
        return null
    }

    private fun read(
        option: Int,
        raw: String,
        sentence: String? = null,
    ): CaseText? {
        val text = raw.trim()
        val head = text.substringBefore('(')
        val parts = text.substringAfter('(', "").removeSuffix(")").splitAt(',')
        return when {
            !text.endsWith(')') -> unknown(text)
            head == AGAINST && sentence == null && parts.size == PAIR -> read(option, parts.last(), parts.first())
            head == GROUNDS || head == LACKS -> CaseText(option, sentence, head, parts)
            else -> unknown(text)
        }
    }

    private fun unknown(text: String): Nothing? =
        problem("Here a case has to stand, grounds(...) or lacks(...), and not $text.")

    private fun target(case: CaseText): Target? {
        val from = (if (case.lacks) rightCase(case) else case) ?: return null
        val grounds =
            when {
                case.lacks -> lacking(case, from) ?: return null
                from.parts == listOf(ANYTHING) -> Grounds(emptyList())
                else -> Grounds(from.parts.map { ground(it) ?: return null })
            }
        return if (from.sentence == null) grounds else Target.Against(ClaimId(from.sentence), grounds)
    }

    /** The case that [lack] speaks about: the only right one, or the one with the same sentence. */
    private fun rightCase(lack: CaseText): CaseText? {
        val found = right.filter { lack.sentence == null || it.sentence == lack.sentence }
        return when {
            option(
                lack,
            ).result == OptionResult.RIGHT -> problem("$lack stands on a right option. A right case lacks nothing.")

            right.isEmpty() -> null

            found.isEmpty() -> problem("$lack goes with the sentence ${lack.sentence}, which no right option says.")

            found.size > ONE -> problem("$lack could mean several right options. Write against(<sentence>, $lack).")

            else -> found.single()
        }
    }

    private fun lacking(
        lack: CaseText,
        from: CaseText,
    ): Grounds? {
        val size = from.parts.filter { it != ANYTHING }.size
        val number = lack.parts.singleOrNull()?.toIntOrNull()
        if (number == null || number !in ONE..size) {
            return problem("$lack: the right case \"${option(from).label}\" has $size grounds, counted from 1.")
        }
        return Grounds(from.parts.map { ground(it) ?: return null }, number.dec())
    }

    private fun ground(text: String): SetOf? {
        val some = SOME.matchEntire(text)
        val papers = (some?.groupValues?.last() ?: text).splitAt('|').map { paperOrNull(it) ?: return null }.toSet()
        val enough = if (some == null) ONE else some.groupValues[ONE].toIntOrNull()
        if (enough == null || enough !in ONE..papers.size) {
            return problem("$text asks for more papers than it names, or for none.")
        }
        return SetOf(papers, enough)
    }

    private fun paperOrNull(text: String): Target? {
        val found = paper(text)
        if (found is Target.Pin || found is Target.File || found is Target.Message) return found
        return problem(
            "$text cannot be laid. A ground takes a pin(...), a file(...) or a message(...) that the script has.",
        )
    }
}

/** Parts a line at [mark], but not inside brackets or quotes. */
internal fun String.splitAt(mark: Char): List<String> {
    var depth = ROOT
    var quoted = false
    val parts = mutableListOf(StringBuilder())
    for (char in this) {
        if (char == '"') quoted = !quoted
        if (!quoted && char == '(') depth++
        if (!quoted && char == ')') depth--
        if (char == mark && !quoted && depth == ROOT) parts.add(StringBuilder()) else parts.last().append(char)
    }
    return parts.map { it.toString().trim() }
}

private const val GROUNDS = "grounds"
private const val LACKS = "lacks"
private const val AGAINST = "against"
private const val ANYTHING = "*"
private const val ROOT = 0
private const val ONE = 1
private const val PAIR = 2
private val SOME = Regex("""(\d+) of \((.*)\)""")
