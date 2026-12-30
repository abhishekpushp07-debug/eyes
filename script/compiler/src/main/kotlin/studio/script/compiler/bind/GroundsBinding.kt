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
        if (right.isNotEmpty()) {
            unproved().forEach {
                problem(
                    "\"$it\" is right and stands on nothing, so nobody can say it.",
                )
            }
        }
        val targets = cases.mapNotNull { case -> target(case)?.let { case to it } }
        targets.groupBy({ it.second }) { it.first }.values.forEach(::once)
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        return Outcome.Ok(targets.groupBy({ it.first.option }) { it.second }.mapValues { it.value.distinct() })
    }

    /** What is right by a list alone. In a case he lays papers, and an option without them never comes. */
    private fun unproved(): List<String> =
        choice.item.options
            .filterIndexed { index, option -> option.result == OptionResult.RIGHT && cases.none { it.option == index } }
            .map { it.label }

    private fun once(same: List<CaseText>) {
        val labels = same.map { "\"${option(it).label}\"" }.distinct()
        if (labels.size <= ONE) return
        val where = labels.joinToString(" and ")
        problem("${same.first()} stands twice, on $where. Only the first would ever speak.")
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

    /** The case that [lack] speaks about: the first right one, or the first with the same sentence. */
    private fun rightCase(lack: CaseText): CaseText? {
        val found = right.filter { lack.sentence == null || it.sentence == lack.sentence }
        val onRight = option(lack).result == OptionResult.RIGHT
        return when {
            onRight -> problem("$lack stands on a right option. A right case lacks nothing.")
            right.isEmpty() -> null
            found.isEmpty() -> problem("$lack goes with the sentence ${lack.sentence}, which no right option says.")
            else -> found.first()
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
        val takes = "A ground takes a pin(...), a file(...) or a message(...) of the script"
        return problem("$text cannot be laid. $takes, but no line that is only a reply.")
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
