package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.BranchParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class BranchParserTest {
    @Test
    fun preservesDescriptionAndExpressionSpelling() {
        val parser = BranchParser(FILE)
        val description = "A constable is at the console, and the cue is still hers"
        val line = Lexer.lex("% IF RIG-WHY | $description", FIRST) as RawLine.BranchOpen
        val branch = assertNotNull(parser.open(line).getOrNull())
        assertEquals("RIG-WHY", parser.current)
        assertEquals(listOf(false, true), branch.expr.terms.map { it.negated })
        assertEquals(description, branch.desc)
        assertEquals("RIG-WHY", parser.close(end).getOrNull())
        assertNull(parser.current)
        assertEquals(Unit, parser.finish().getOrNull())
    }

    @Test
    fun reportsEachStructuralErrorAtTheRelevantLine() {
        val nested = BranchParser(FILE)
        nested.open(start)
        val issue = nested.open(start.copy(line = SECOND)).problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_BRANCH_NESTED, issue.code)
        assertEquals(SourceRef(FILE, SECOND), issue.ref)
        assertNull(nested.close(end).getOrNull())
        assertEquals("ONLY", nested.close(end).getOrNull())
        val stray = BranchParser(FILE).close(end).problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_BRANCH_STRAY, stray.code)
        assertEquals(SourceRef(FILE, SECOND), stray.ref)
        val unclosed = BranchParser(FILE)
        unclosed.open(start)
        val missing = unclosed.finish().problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_BRANCH_UNCLOSED, missing.code)
        assertEquals(SourceRef(FILE, FIRST), missing.ref)
    }

    @Test
    fun mapsKernelFailuresToTheOpenAndRecoversAtEnd() {
        val parser = BranchParser(FILE)
        val cases =
            mapOf(
                "bad | lowercase" to ProblemCode.PARSE_FLAG_EXPR,
                "FLAG" to ProblemCode.PARSE_FLAG_EXPR,
                "X-X | impossible" to ProblemCode.SEMANTIC_BRANCH_UNSATISFIABLE,
            )
        for ((text, code) in cases) {
            val problem = parser.open(start.copy(text = text)).problemsOrEmpty().single()
            assertEquals(code, problem.code)
            assertEquals(SourceRef(FILE, FIRST), problem.ref)
            assertEquals(emptyList(), parser.close(end).problemsOrEmpty())
        }
    }

    private val start = RawLine.BranchOpen(FIRST, "ONLY | check")
    private val end = RawLine.BranchClose(SECOND, "")

    private companion object {
        const val FILE = "branch.story"
        const val FIRST = 1
        const val SECOND = 2
    }
}
