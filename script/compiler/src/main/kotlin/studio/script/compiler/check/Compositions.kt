package studio.script.compiler.check

import studio.script.compiler.bind.struck
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTarget.Companion.STRUCK
import studio.script.model.ir.InteractionDef
import studio.script.model.story.Clause
import studio.script.model.story.ClauseRule
import studio.script.model.story.Statement
import java.math.BigInteger

/**
 * Every page somebody can write on this form: for each place one sentence or none, for a reply every set of its words.
 * With a pen a line can also stand there struck out. Only the lines that [asked] names are counted so, for the others change
 * nothing in return. A page with nothing left standing cannot be signed.
 */
public class Compositions(
    private val form: Statement,
    asked: Collection<String> = emptyList(),
) {
    /** The pages of a form as the answers of its [question] tell them apart. */
    public constructor(form: Statement, question: InteractionDef) : this(
        form,
        question.options
            .flatMap { it.targets }
            .filterIsInstance<ClauseTarget>()
            .flatMap { it.terms?.struck().orEmpty() },
    )

    private val struck = asked.filter { form.pen && it.startsWith(STRUCK) }.map { it.removePrefix(STRUCK) }.toSet()
    private val places: List<Place> =
        form
            .places()
            .map { place -> place.filterNot { it.retired } }
            .filter { it.isNotEmpty() }
            .map { place -> Place(place.first().run { slot ?: id }, place.map { it.id }, struck) }

    /** How many there are, before the first is built. */
    public val count: BigInteger = places.product { it.pages } - places.product { it.blank }

    /** Each one as the player would hand it in, the shortest first and else in the order of the form. None is built early. */
    private val all: Sequence<List<String>> =
        (ONE..places.sumOf { it.longest })
            .asSequence()
            .flatMap { pages(it) }
            .filter { page -> page.any { !it.startsWith(STRUCK) } }

    internal val written: List<List<String>> by lazy { all.toList() }

    /** Those the paper itself lets him sign. */
    public val pages: List<List<String>> by lazy { written.filter { refusing(it) == null } }

    /** Those it sends back to him before anybody reads them. */
    public val refused: List<List<String>> by lazy { written.filter { refusing(it) != null } }

    /** Why no answer can be tried on this form: more pages than anybody can check, or none that keeps the rules. */
    internal val fault: String? by lazy { if (count > MOST.toBigInteger()) excess() else hopeless() }

    private fun excess(): String {
        val costly = places.sortedByDescending { it.pages }.take(COSTLY).joinToString { "\"${it.name}\" (${it.pages})" }
        // Struck lines only make a page longer, and there may be more ways to strike than anybody has time for.
        val short = Compositions(form).all.take(MOST).run { firstOrNull { refusing(it) == null } ?: first() }
        return "He could write $count different pages on this form, and $MOST are the limit. " +
            "Most of them come from $costly. The shortest is:\n${reads(short)}"
    }

    /** Every page of so many lines, from this place of the form on. */
    private fun pages(
        lines: Int,
        from: Int = FIRST,
    ): Sequence<List<String>> {
        val place = places.getOrNull(from) ?: return listOf(emptyList<String>()).filter { lines == NONE }.asSequence()
        return place.contents.asSequence().filter { it.size <= lines }.flatMap { here ->
            pages(lines - here.size, from.inc()).map { here + it }
        }
    }

    private fun hopeless(): String? {
        var left = written
        for (rule in form.rules) {
            val kept = left.filter { keeps(it, rule) }
            if (kept.isEmpty() && left.isNotEmpty()) {
                return "Nobody can sign this form. Whatever he writes, it asks \"${rule.why}\", here too:\n${reads(
                    left.first(),
                )}"
            }
            left = kept
        }
        return null
    }

    /** The rule of the form that keeps this page from being signed. */
    internal fun refusing(page: List<String>): ClauseRule? = form.rules.find { !keeps(page, it) }

    private fun keeps(
        page: List<String>,
        rule: ClauseRule,
    ) = rule.keeps(form.clauses.filter { it.id in page })

    /** The page as he reads it. */
    internal fun reads(page: List<String>): String {
        val lines = page.map { token -> sentence(token).text + if (token.startsWith(STRUCK)) " (struck out)" else "" }
        return if (form.kind ==
            Statement.Kind.REPLY
        ) {
            MARGIN + lines.joinToString(" ")
        } else {
            lines.joinToString("\n") { MARGIN + it }
        }
    }

    private fun sentence(token: String): Clause = form.clauses.first { it.id == token.removePrefix(STRUCK) }

    private class Place(
        val name: String,
        private val sentences: List<String>,
        asked: Set<String>,
    ) {
        private val struck = sentences.filter(asked::contains)
        val blank: BigInteger = BigInteger.TWO.pow(struck.size)
        val pages: BigInteger = blank * sentences.size.inc().toBigInteger()

        val longest: Int = struck.size.inc()

        /** Whatever stands comes before nothing, so of two pages of one length the first is the one that begins the form. */
        val contents: List<List<String>> by lazy {
            struck.subsets().flatMap { out -> sentences.map { out + it } + listOf(out) }
        }

        private fun List<String>.subsets(): List<List<String>> =
            fold(listOf(emptyList())) { sets, id -> sets + sets.map { it + (STRUCK + id) } }
    }

    private fun List<Place>.product(count: (Place) -> BigInteger): BigInteger =
        fold(BigInteger.ONE) { all, place -> all * count(place) }

    internal companion object {
        const val MOST: Int = 4_096
        private const val COSTLY = 3
        private const val NONE = 0
        private const val FIRST = 0
        private const val ONE = 1
        private const val MARGIN = "    "
    }
}
