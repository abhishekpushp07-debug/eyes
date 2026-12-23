package studio.kernel

import org.junit.Test
import kotlin.test.assertEquals

class DiagnosticsTest {
    @Test
    fun sortsBySeverityFileAndLineAndRendersColumn() {
        val problem =
            Problem(
                ProblemCode.SEMANTIC_PIN_UNDEFINED,
                Severity.ERROR,
                "pin P99 is used before it is defined",
                SourceRef("story", FIRST, COLUMN),
            )
        val earlier = problem.copy(severity = Severity.WARNING, ref = SourceRef("a", FIRST))
        val hidden = problem.copy(ref = SourceRef("title/builders/secret", FIRST, FIRST))
        val result =
            Diagnostics.render(listOf(hidden, earlier, problem)) { file, line ->
                check(file == "a" || file == "story")
                assertEquals(FIRST, line)
                "  P99"
            }
        assertEquals(
            """
            story:1:3: error SEMANTIC_PIN_UNDEFINED: pin P99 is used before it is defined
              P99
              ^
            title/builders/secret:1:1: error SEMANTIC_PIN_UNDEFINED: pin P99 is used before it is defined
            [hidden: builders file]
            a:1: warning SEMANTIC_PIN_UNDEFINED: pin P99 is used before it is defined
              P99
            2 errors, 1 warning
            """.trimIndent(),
            result,
        )
    }

    @Test
    fun neverRequestsPrivateLinesAndHandlesAbsentSources() {
        val plain = Problem(ProblemCode.ID_INVALID, Severity.ERROR, "bad id")
        val ref = SourceRef("x\\BUILDERS\\hidden", FIRST)
        val hidden = Diagnostics.render(listOf(plain.copy(ref = ref))) { _, _ -> error("private file opened") }
        assertEquals(
            "x\\BUILDERS\\hidden:1: error ID_INVALID: bad id\n[hidden: builders file]\n1 error, 0 warnings",
            hidden,
        )
        assertEquals("error ID_INVALID: bad id\n1 error, 0 warnings", Diagnostics.render(listOf(plain)))
        assertEquals("0 errors, 0 warnings", Diagnostics.render(emptyList()))
        assertEquals(
            "file:1: error ID_INVALID: bad id\n1 error, 0 warnings",
            Diagnostics.render(listOf(plain.copy(ref = SourceRef("file", FIRST)))),
        )
    }

    @Test
    fun preservesTabsAndOrdersLinesBeforeColumns() {
        val problem = Problem(ProblemCode.PARSE_TIME, Severity.ERROR, "time", SourceRef("a", SECOND, SECOND))
        val first = problem.copy(ref = SourceRef("a", FIRST, Int.MAX_VALUE))
        val output = Diagnostics.render(listOf(problem, first)) { _, _ -> "\tx" }
        assertEquals(
            "a:1:2147483647: error PARSE_TIME: time\n\tx\n\t ^\na:2:2: error PARSE_TIME: time\n\tx\n\t^\n2 errors, 0 warnings",
            output,
        )
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val COLUMN = 3
    }
}
