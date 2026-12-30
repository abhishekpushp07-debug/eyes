package studio.kernel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

internal class SplitTest {
    @Test
    fun allShippedCases() {
        val cases = File("../titles/_fixtures/split-cases.jsonl").readLines()
        assertEquals(CASE_COUNT, cases.size)
        for (line in cases) {
            val strings = stringLiteral.findAll(line).map { decode(it) }.iterator()
            assertEquals("in", strings.next())
            val input = strings.next()
            assertEquals("out", strings.next())
            val expected = strings.asSequence().toList()
            val result = Split.outsideQuotes(input)
            assertEquals(input, expected, result.value)
            if (input.count { it == '"' } % PAIR_SIZE == EVEN) {
                assertTrue(result.warnings.isEmpty())
            } else {
                assertUnbalanced(result)
            }
        }
    }

    @Test
    fun anOpenQuotePreservesTheRestOfTheLine() {
        val result = Split.outsideQuotes(" first · \"one · two · three ")
        assertEquals(listOf("first", "\"one · two · three"), result.value)
        assertUnbalanced(result)
    }

    @Test
    fun quotesThatAKeyboardHasBentHoldTogetherToo() {
        val result = Split.outsideQuotes("first · “one · two” · „three · four“")
        assertEquals(listOf("first", "“one · two”", "„three · four“"), result.value)
        assertTrue(result.warnings.isEmpty())
        assertUnbalanced(Split.outsideQuotes("“one · two"))
    }

    @Test
    fun customSeparatorsAreLiteralAndEmptyPartsAreDropped() {
        val result = Split.outsideQuotes("||  || left ||\"a||b\"||||right||", "||")
        assertEquals(listOf("left", "\"a||b\"", "right"), result.value)
        assertTrue(result.warnings.isEmpty())
        assertTrue(Split.outsideQuotes("   ").value.isEmpty())
        assertEquals(listOf("abc"), Split.outsideQuotes(" abc ", "").value)
    }

    private fun assertUnbalanced(result: Checked<List<String>>) {
        val problem = result.warnings.single()
        assertEquals(ProblemCode.PARSE_QUOTE_UNBALANCED, problem.code)
        assertEquals(Severity.WARNING, problem.severity)
    }

    // The fixture contains string keys and values with escaped double quotes only.
    private fun decode(match: MatchResult): String {
        val raw = match.groupValues.last()
        return raw.replace("\\\"", "\"")
    }

    private companion object {
        val stringLiteral = Regex(""""([^"\\]*+(?:\\.[^"\\]*+)*+)"""")
        const val CASE_COUNT = 12
        const val PAIR_SIZE = 2
        const val EVEN = 0
    }
}
