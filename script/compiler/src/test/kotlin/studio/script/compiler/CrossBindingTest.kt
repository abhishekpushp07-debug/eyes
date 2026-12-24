package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.script.compiler.bind.CrossIssue
import studio.script.compiler.bind.CrossOption
import studio.script.compiler.bind.validateCross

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
}
