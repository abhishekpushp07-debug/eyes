package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.kernel.ProblemCode
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.CrossIssue
import studio.script.compiler.bind.CrossOption
import studio.script.compiler.bind.validateCross
import studio.script.model.ir.Target
import studio.testkit.Fixtures

class CrossBindingTest {
    private val claims = mapOf("one" to "alpha", "two" to "beta", "three" to "gamma")
    private val source = listOf("alpha, beta", "gamma.")
    private val prefix = CrossOption("one", listOf("a", "b"), true)
    private val longer = CrossOption("one", listOf("a", "b", "c"))

    private fun validate(vararg options: CrossOption<String, String>): CrossIssue? =
        validateCross(claims, source, options.toList(), String::equals)

    @Test
    fun quotesMustMatchWholeAuthoredWords() {
        assertNull(validate(longer, prefix))
        listOf("invented", "alp", " ").forEach { quote ->
            val bad = claims + ("one" to quote)
            val issue = validateCross(bad, source, listOf(longer), String::equals)
            assertEquals(CrossIssue.BIND_CLAIM_NOT_IN_SCRIPT, issue)
        }
        assertEquals(CrossIssue.UNKNOWN_CLAIM, validate(longer.copy(claim = "absent")))
    }

    @Test
    fun openPatternsShadowOnlyLaterOptionsWithTheSameClaimAndPrefix() {
        assertEquals(CrossIssue.BIND_SEQUENCE_SHADOWED, validate(prefix, longer))
        assertEquals(CrossIssue.BIND_SEQUENCE_SHADOWED, validate(prefix, longer.copy(openTail = true)))
        assertEquals(CrossIssue.SEQUENCE_TOO_SHORT, validate(prefix.copy(sequence = listOf("a"))))
        assertNull(validate(prefix, longer.copy(claim = "two")))
        assertNull(validate(prefix, longer.copy(sequence = listOf("b", "a"))))
    }

    @Test
    fun miniClaimsAndSequencesAreCheckedInOptionOrder() {
        val source = storySource("_fixtures/mini")
        val tree = storyTree(source)
        val last = tree.episodes.last()
        val text = Fixtures.read("titles/_fixtures/mini/seasons/s1/e2.bind.toml")

        fun bind(value: String) = Binder.apply(tree, mapOf(last.number to bindingFile(value)))
        val valid = bind(text)
        assertEquals(tree.problems, valid.problems)
        val data =
            valid.episodes
                .last()
                .bindings.overrides
        assertEquals(
            CLAIMS,
            data.choices.values
                .single()
                .block
                .children("claim")
                .size,
        )
        val nested =
            data.targets.values
                .flatten()
                .filterIsInstance<Target.Against>()
                .map { it.target }
        assertEquals(listOf(false, true), nested.filterIsInstance<Target.Sequence>().map { it.openTail })
        val unquoted = bind(text.replace("the hatch is rattling", "a bell was ringing"))
        assertEquals(ProblemCode.BIND_CLAIM_NOT_IN_SCRIPT, unquoted.problems.last().code)
        val overlap =
            text
                .replace("pin(P04), pin(P03), *", "pin(P03), pin(P04), pin(P02)")
                .replace("pin(P03), pin(P04))", "pin(P03), pin(P04), *)")
        assertEquals(ProblemCode.BIND_SEQUENCE_SHADOWED, bind(overlap).problems.last().code)
    }

    private companion object {
        const val CLAIMS = 3
    }
}
