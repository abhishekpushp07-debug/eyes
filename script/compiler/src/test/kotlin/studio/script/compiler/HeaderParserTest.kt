package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.HeaderParser
import studio.script.compiler.parse.RawHeader
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class HeaderParserTest {
    @Test
    fun parsesAllPublishedHeaders() {
        val names = listOf("Tareekh", "Teen Niyam", "Bachav", "Ek Light Wala", "21.15", "Sister Lata")
        val dates = listOf("22", "23", "23", "24", "25", "26")
        names.forEachIndexed { index, name ->
            val number = index.inc()
            val file = "titles/tareekh/seasons/s1/e$number.txt"
            val header = assertNotNull(HeaderParser.parse(Lexer.lines(Fixtures.read(file)), file).getOrNull())
            assertEquals(number, header.n)
            assertEquals(name, header.title)
            assertEquals(dates[index] + " Feb 2028", header.date)
        }
    }

    @Test
    fun retainsDateSpellingAndLoglinePipes() {
        val source = "\n  = EP 1 | Arrival | 01 Mar 2020 | turn | around"
        val expected = RawHeader(FIRST, "Arrival", "01 Mar 2020", "turn | around")
        assertEquals(expected, HeaderParser.parse(Lexer.lines(source), FILE).getOrNull())
    }

    @Test
    fun rejectsMissingMisplacedAndMalformedHeaders() {
        rejects("", ProblemCode.PARSE_HEADER_POSITION)
        rejects("* event\n$HEADER", ProblemCode.PARSE_HEADER_POSITION)
        rejects(HEADER + "\n".repeat(LATER.dec()) + HEADER, ProblemCode.PARSE_HEADER_POSITION, LATER)
        rejects("= EP 1 | Arrival | 1 Mar 2020", ProblemCode.PARSE_HEADER)
        rejects("= EP one | Arrival | 1 Mar 2020 | enter", ProblemCode.PARSE_HEADER)
        rejects("= EP 1 | Arrival | 31 Feb 2020 | enter", ProblemCode.PARSE_TIME)
    }

    private fun rejects(
        text: String,
        code: ProblemCode,
        line: Int = FIRST,
    ) {
        val problem = HeaderParser.parse(Lexer.lines(text), FILE).problemsOrEmpty().single()
        assertEquals(code, problem.code)
        assertEquals(SourceRef(FILE, line), problem.ref)
    }

    private companion object {
        const val FILE = "header.story"
        const val HEADER = "= EP 1 | Arrival | 1 Mar 2020 | enter"
        const val FIRST = 1
        const val LATER = 40
    }
}
