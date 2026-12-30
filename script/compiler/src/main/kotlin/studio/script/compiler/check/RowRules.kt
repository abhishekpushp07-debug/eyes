package studio.script.compiler.check

import studio.script.compiler.bind.word
import studio.script.model.nearestKey
import studio.script.model.story.Clause
import studio.script.model.story.Statement

/**
 * What the rows of a form promise each other, whatever question it lies at. The answers are not looked at before all of this
 * holds, or the writer would read about pages that only a slip of his allows.
 */
internal class RowRules(
    private val form: Statement,
) {
    private val reply = form.kind == Statement.Kind.REPLY
    private val offered = form.clauses.filterNot { it.retired }

    /** The key inside the form, `.rules[0].why`, and what is wrong there. */
    fun faults(): List<Pair<String, String>> = names() + (if (reply) reply() else places()) + rules()

    private fun names(): List<Pair<String, String>> =
        form.clauses.flatMap { clause ->
            val ids = listOf(clause.id).map { clause.key(".id") to it }
            (ids + clause.says.map { clause.key(".says") to it })
                .filter { (_, name) -> name.word() == null }
                .map { (key, name) -> key to "\"$name\" is no name. Use letters, digits and dashes" }
        }

    private fun reply(): List<Pair<String, String>> {
        val spaced = offered.filter { clause -> clause.text.any(Char::isWhitespace) }
        val extra = offered.drop(PLACES).firstOrNull()
        return spaced.map { it.key(".text") to "A reply is put together from single words. Make two rows of it" } +
            listOfNotNull(extra?.let { it.key() to "A reply has $PLACES words to choose from, not more" })
    }

    private fun places(): List<Pair<String, String>> {
        val places = form.places().map { place -> place.filterNot { it.retired } }.filter { it.isNotEmpty() }
        val full = places.mapNotNull { it.drop(SENTENCES).firstOrNull() }
        val extra = places.drop(PLACES).firstOrNull()?.first()
        return full.map { it.key() to "A place has $SENTENCES sentences to choose from, not more" } +
            listOfNotNull(extra?.let { it.key() to "A form has $PLACES places, not more. Give two sentences one slot" })
    }

    private fun rules(): List<Pair<String, String>> {
        val said = offered.flatMap { it.says }.toSet()
        return form.rules.flatMapIndexed { row, rule ->
            val unsaid = rule.tags.filter { it !in said }.map { unsaid(it, said) }
            val both = offered.filter { rule.apart.isNotEmpty() && it.says.containsAll(rule.apart) }
            val torn =
                both.map {
                    "\"${it.id}\" says both, so nobody could ever sign it. Take one of the two from its says"
                }
            val key =
                listOf("needs" to rule.needs, "bars" to rule.bars).find { (_, tag) -> tag != null }?.first ?: "apart"
            (unsaid + torn).map { ".rules[$row].$key" to it }
        }
    }

    private fun unsaid(
        tag: String,
        said: Set<String>,
    ): String {
        val way =
            if (offered.any { it.id == tag }) {
                "Give the sentence of that name says = [\"$tag\"]"
            } else {
                nearestKey(tag, said)?.let { "Did you mean \"$it\"?" } ?: "Give a sentence says = [\"$tag\"]"
            }
        return "No sentence of this form says \"$tag\". $way"
    }

    private fun Clause.key(field: String = "") = ".clauses[${form.clauses.indexOf(this)}]$field"

    private companion object {
        const val PLACES = 12
        const val SENTENCES = 6
    }
}
