package studio.kernel

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

class OutcomeTest {
    private val first = Problem(ProblemCode.ID_INVALID, Severity.ERROR, "Missing id")
    private val second = Problem(ProblemCode.PARSE_TIME, Severity.ERROR, "Missing time")
    private val warning = Problem(ProblemCode.SEMANTIC_CLOCK_BACK, Severity.WARNING, "Earlier")
    private val left: Outcome<String> = Outcome.Err(listOf(first))
    private val right: Outcome<Int> = Outcome.Err(listOf(second))

    @Test
    fun diagnosticsStayFrozenAfterConstruction() {
        val warnings = mutableListOf(warning)
        val errors = mutableListOf(first, second)
        val checked = Checked("value", warnings)
        val ok = Outcome.Ok("value", warnings)
        val err = Outcome.Err(errors)
        warnings.clear()
        errors.clear()
        assertEquals(listOf(warning), checked.warnings)
        assertEquals(listOf(warning), ok.warnings)
        assertEquals(listOf(first, second), err.problems)
        for (view in listOf(checked.warnings, ok.problemsOrEmpty(), err.problemsOrEmpty())) {
            val writable = view as? MutableList<Problem> ?: continue
            assertFailsWith<UnsupportedOperationException> { writable.clear() }
        }
    }

    @Test
    fun preservesBothProblemListsAndTheirOrder() {
        assertEquals(Outcome.Err(listOf(first, second)), left.zip(right))
        assertEquals(Outcome.Err(listOf(second, first)), right.zip(left))
        assertEquals(listOf(first), Outcome.Ok("x").zip(left).problemsOrEmpty())
        assertEquals(listOf(first, warning), left.zip(Outcome.Ok("x", listOf(warning))).problemsOrEmpty())
    }

    @Test
    fun errorSkipsTransforms() {
        assertNull(left.getOrNull())
        assertSame(left, left.map { error("unexpected map") })
        assertSame(left, left.flatMap<String> { error("unexpected flatMap") })
    }

    @Test
    fun composesValuesWithWarnings() {
        val notes = listOf(warning)
        val checked = Checked("value", notes)
        assertEquals(checked, Outcome.Ok(checked).getOrNull())
        val item = Outcome.Ok("v", notes)
        assertEquals(Outcome.Ok("value", notes), item.map { it + "alue" })
        assertEquals(Outcome.Ok("vv", notes + notes), item.flatMap { a -> item.map { a + it } })
        assertEquals(listOf(warning, first), item.flatMap { left }.problemsOrEmpty())
        assertEquals(Outcome.Ok("vv", notes + notes), item.zip(item, String::plus))
        assertEquals(Outcome.Ok("v" to "x", notes), item.zip(Outcome.Ok("x")))
        assertEquals(emptyList(), Outcome.Ok("x").problemsOrEmpty())
        assertEquals(emptyList(), Checked("x").warnings)
    }
}
