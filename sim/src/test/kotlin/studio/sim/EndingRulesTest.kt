package studio.sim

import org.junit.Test
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.check.TitleRules
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class EndingRulesTest {
    private val first = FlagId("A")
    private val second = FlagId("B")
    private val third = FlagId("C")
    private val rules =
        listOf(
            EndingRule.ExactlyOneOf(TWO, setOf(first, second, third)),
            EndingRule.NeverTogether(first, second),
            EndingRule.AlwaysBy(TWO, third),
        )

    @Test
    fun authoredRulesRemainSeparateFromStaticCompilerChecks() {
        val text =
            """
            [[simulation.rules]]
            type = "exactly-one-of"
            episode = 2
            flags = ["A", "B", "C"]
            [[simulation.rules]]
            type = "never-together"
            flags = ["A", "B"]
            [[simulation.rules]]
            type = "always-by"
            episode = 2
            flag = "C"
            """.trimIndent()
        val parsed = assertNotNull(read(text).getOrNull())
        val both = setOf(first, second)
        assertEquals(
            EndingRules.check(BOTH_SEED, listOf(setOf(third), both), rules),
            EndingRules.check(BOTH_SEED, listOf(setOf(third), both), parsed),
        )
        assertEquals(listOf(RuleFailure(BOTH_SEED, ONE, ONE)), EndingRules.during(BOTH_SEED, ONE, both, parsed))
    }

    @Test
    fun rejectMalformedRulesWithoutLeakingNames() {
        val cases =
            listOf(
                """type = "unknown" """,
                """type = "never-together"
flags = ["A", "A"]""",
                """type = "exactly-one-of"
episode = 0
flags = ["A", "B"]""",
                """type = "exactly-one-of"
episode = 1
flags = []""",
                """type = "always-by"
episode = "1"
flag = "C" """,
                """type = "always-by"
episode = 1
flag = "private" """,
            )
        for (text in cases) {
            val failure = assertIs<Outcome.Err>(read("[[simulation.rules]]\n$text"))
            val problem = failure.problems.single()
            assertEquals(ProblemCode.PARSE_VALUE_INVALID, problem.code)
            assertTrue("private" !in problem.message)
        }
        assertEquals(emptyList(), read("").getOrNull())
    }

    private fun read(text: String): Outcome<List<EndingRule>> {
        val path = Files.createTempFile("rules", ".toml")
        try {
            Files.writeString(path, text)
            assertNotNull(TitleRules.read(path).getOrNull())
            return EndingRules.read(path)
        } finally {
            Files.deleteIfExists(path)
        }
    }

    @Test
    fun multipleOrAbsentEndingsReportTheFailingSeed() {
        val both = listOf(setOf(third), setOf(first, second))
        assertEquals(
            listOf(RuleFailure(BOTH_SEED, TWO, ZERO), RuleFailure(BOTH_SEED, TWO, ONE)),
            EndingRules.check(BOTH_SEED, both, rules),
        )
        assertEquals(
            listOf(RuleFailure(MISSING_SEED, TWO, ZERO)),
            EndingRules.check(MISSING_SEED, listOf(setOf(third), emptySet()), rules),
        )
        val late = listOf(emptySet(), setOf(first), setOf(third))
        assertEquals(listOf(RuleFailure(LATE_SEED, TWO, TWO)), EndingRules.check(LATE_SEED, late, rules))
    }

    @Test
    fun priorOrCurrentEvidenceSatisfiesTheDeadline() {
        for (flag in listOf(first, second, third)) {
            assertTrue(EndingRules.check(GOOD_SEED, listOf(setOf(third), setOf(flag)), rules).isEmpty())
        }
    }
}

private const val BOTH_SEED = 7L
private const val GOOD_SEED = 10L
private const val LATE_SEED = 9L
private const val MISSING_SEED = 8L
private const val ONE = 1
private const val TWO = 2
private const val ZERO = 0
