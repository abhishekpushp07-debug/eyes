package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.MessageParser
import studio.script.compiler.parse.RawMessage
import studio.script.model.Vocab
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class MessageParserTest {
    @Test
    fun keepsNamesDatesMediaAndLaterDelimiters() {
        val line = Fixtures.read("titles/tareekh/seasons/s1/e1.txt").lines()[SYSTEM_LINE.dec()]
        val system = parse(line)
        assertEquals(RawMessage("07:31", "~Khata", line.substringAfter(": "), false, LINE), system)
        val archive = parse("7 Aug 2026 Yash Bhatia: hello")
        assertEquals(RawMessage("7 Aug 2026", "Yash Bhatia", "hello", false, LINE), archive)
        assertEquals("[photo]", parse("19:31 Advait: [photo]").text)
        assertEquals("Monday: closed", parse("8:00 Desk: Monday: closed").text)
        assertEquals("", parse("8:00 Desk: ").text)
    }

    @Test
    fun usesExactPlayerToken() {
        assertTrue(parse("9:00 SELF: here").me)
        assertFalse(parse("9:00 Self: here").me)
    }

    @Test
    fun reportsTheSourceAndOnlyEightyCodePoints() {
        val short = read("hello there").problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_LINE, short.code)
        assertEquals(SourceRef(FILE, LINE), short.ref)
        assertTrue(short.message.endsWith("hello there"))
        val prefix = "🍐".repeat(PREVIEW)
        assertTrue(
            read(prefix + "hidden")
                .problemsOrEmpty()
                .single()
                .message
                .endsWith(prefix),
        )
    }

    private fun parse(source: String) = assertNotNull(read(source).getOrNull())

    private fun read(source: String) =
        MessageParser.parse(Lexer.lex(source, LINE) as RawLine.Candidate, FILE, Vocab(me = "SELF"))

    private companion object {
        const val SYSTEM_LINE = 27
        const val PREVIEW = 80
        const val LINE = 7
        const val FILE = "message.story"
    }
}
