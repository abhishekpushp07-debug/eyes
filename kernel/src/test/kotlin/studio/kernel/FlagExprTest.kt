package studio.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random

internal class FlagExprTest {
    @Test
    fun everyFixtureMatchesTheReferenceConjunctionAcrossSeededFlagSets() {
        val lines = File("../titles/_fixtures/exprs.txt").readLines().distinct()
        assertEquals(EXPRESSION_COUNT, lines.size)
        val expressions = lines.associateWith { raw -> checkNotNull(FlagExpr.parse(raw).getOrNull()) { raw } }
        val universe = lines.flatMap { line -> flagName.findAll(line).map { it.value } }.distinct()
        val random = Random(SEED)
        repeat(FLAG_SETS) {
            val active = universe.filterTo(mutableSetOf()) { random.nextBoolean() }
            val flags = active.mapTo(mutableSetOf(), ::FlagId)
            for ((raw, expression) in expressions) {
                assertEquals(raw, referenceHolds(raw, active), expression.holds(flags))
            }
        }
        for ((raw, expression) in expressions) assertEquals(raw, expression.toString())
    }

    @Test
    fun canonicalSpellingDropsOnlyTheLeadingPlus() {
        val expression = checkNotNull(FlagExpr.parse("+A_B-2+A_B").getOrNull())
        assertEquals("A_B-2+A_B", expression.toString())
        assertEquals(setOf(FlagId("A_B"), FlagId("2")), expression.flags)
        assertTrue(expression.holds(setOf(FlagId("A_B"))))
        assertFalse(expression.holds(expression.flags))
    }

    @Test
    fun constructorSnapshotsTerms() {
        val original = mutableListOf(FlagExpr.Term(FlagId("A"), negated = true))
        val expression = FlagExpr(original)
        original.clear()
        assertEquals("-A", expression.toString())
    }

    @Test
    fun rejectsContradictionsAndRequiresCompleteSyntax() {
        for (raw in listOf("A-A", "-A+B+A")) {
            assertError(raw, ProblemCode.SEMANTIC_BRANCH_UNSATISFIABLE)
        }
        for (raw in listOf("", "-", "+", "a+b", "A++B", "A--B", "A- ", "A-B?", "A-A.", "A+B\n", "A B", "É")) {
            assertError(raw, ProblemCode.PARSE_FLAG_EXPR)
        }
    }

    private fun assertError(
        raw: String,
        code: ProblemCode,
    ) {
        val problem = (FlagExpr.parse(raw) as Outcome.Err).problems.single()
        assertEquals(raw, code, problem.code)
        assertEquals(Severity.ERROR, problem.severity)
    }

    private fun referenceHolds(
        raw: String,
        flags: Set<String>,
    ): Boolean =
        referenceTerms.findAll(raw).all { match ->
            val (sign, name) = match.destructured
            if (sign == "-") name !in flags else name in flags
        }

    private companion object {
        val referenceTerms = Regex("([+-]?)([A-Z0-9_]+)")
        val flagName = Regex("[A-Z0-9_]+")
        const val EXPRESSION_COUNT = 60
        const val FLAG_SETS = 200
        const val SEED = 12028L
    }
}
