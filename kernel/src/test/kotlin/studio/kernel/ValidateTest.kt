package studio.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ValidateTest {
    private val code = ProblemCode.ID_INVALID

    @Test
    fun retainsAllIssuesInEncounterOrder() {
        val result =
            validate {
                check(false, code) { "first" }
                warn(false, code) { "note" }
                check(false, code) { "second" }
                check(false, code) { "third" }
            }
        val issues = assertIs<Outcome.Err>(result).problems
        assertEquals(listOf("first", "note", "second", "third"), issues.map { it.message })
        assertEquals(Severity.WARNING, issues.single { it.message == "note" }.severity)
        assertEquals(ERROR_COUNT, issues.count { it.severity == Severity.ERROR })
    }

    @Test
    fun stopsOnlyTheActiveScopeAndKeepsEarlierProblems() {
        val result =
            validate {
                warn(false, code) { "earlier" }
                require(false, code) { "stop" }
                error("executed after stop")
            }
        assertEquals(listOf("earlier", "stop"), result.problemsOrEmpty().map { it.message })
        assertFailsWith<IllegalStateException> { validate<Unit> { error("programmer error") } }
    }

    @Test
    fun carriesWarningsOnSuccessAndDefersMessageCreation() {
        val ref = SourceRef("story", LINE)
        val result =
            validate {
                check(true, code) { error("unused") }
                warn(true, code) { error("unused") }
                require(true, code) { error("unused") }
                warn(false, code, ref) { "review" }
                "value"
            }
        val warning = Problem(code, Severity.WARNING, "review", ref)
        assertEquals(Outcome.Ok("value", listOf(warning)), result)
        assertEquals(Outcome.Ok(Unit), validate {})
    }

    private companion object {
        const val LINE = 1
        const val ERROR_COUNT = 3
    }
}
