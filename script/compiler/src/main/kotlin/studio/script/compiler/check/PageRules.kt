package studio.script.compiler.check

import studio.kernel.Problem
import studio.script.compiler.bind.struck
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution
import studio.script.model.story.Statement

/**
 * Every page he could sign against every answer of its question. The writer hears of a page that nobody answers, of an
 * answer that nobody gets and of a rule that nothing keeps, and reads the shortest page it happens with as the player would.
 */
internal class PageRules(
    private val form: Statement,
    private val question: InteractionDef,
    /** The answer that is taken when the time runs out. It needs no page. */
    private val silence: Int? = null,
    private val fault: (String) -> Problem,
) {
    private val asked = question.options.map { it.targets.filterIsInstance<ClauseTarget>() }
    private val all = Compositions(form, asked.flatten().flatMap { it.terms?.struck().orEmpty() })

    fun check(): List<Problem> {
        all.fault?.let { return listOf(fault(it)) }
        val heard = all.pages.map(::answers)
        return listOfNotNull(unanswered(all.pages.filterIndexed { page, _ -> heard[page].isEmpty() })) +
            question.options.indices
                .filter { it != silence && heard.none { answers -> it in answers } }
                .map(::unheard)
    }

    /** The pages this answer can be the last word on, the shortest first. A form with a fault of its own has none. */
    fun heard(option: Int): List<List<String>> =
        if (all.fault != null || pushesBack(option)) emptyList() else all.pages.filter { option in answers(it) }

    fun reads(page: List<String>): String = all.reads(page)

    /** Whose answers this page can get. One that pushes it back leaves it to the next when it comes again. */
    private fun answers(page: List<String>): List<Int> {
        val fitting = asked.indices.filter { fits(it, page) }
        val last = fitting.firstOrNull { !pushesBack(it) } ?: return fitting
        return fitting.takeWhile { it <= last }
    }

    private fun fits(
        option: Int,
        page: List<String>,
    ) = asked[option].any { it.allows(page) }

    private fun pushesBack(option: Int) =
        question.resolve == Resolution.RETRY && question.options[option].result == ChoiceResult.WRONG

    private fun unanswered(pages: List<List<String>>): Problem? {
        val shortest = pages.firstOrNull() ?: return null
        val many = "${pages.size} of the ${all.pages.size} pages of this form are like it"
        val way = "Say at an answer what it needs, or give the last one \"clauses()\", which takes whatever is left"
        return fault("He can sign this and nobody answers him:\n${all.reads(shortest)}\n$many. $way")
    }

    private fun unheard(option: Int): Problem {
        val label = question.options[option].label
        val page = all.pages.firstOrNull { fits(option, it) }
        if (page == null) {
            return fault("\"$label\": no page gets this answer: say in targets = [\"clauses(..)\"] which one does")
        }
        val first = question.options[answers(page).last()].label
        val reads = all.reads(page)
        return fault(
            "\"$label\": nobody ever gets this answer: whoever signs this hears \"$first\" first:\n$reads\n" +
                "Ask for more there",
        )
    }
}
