package studio.script.compiler

import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class LexerTest {
    @Test
    fun recognizesEveryPrefixAndPreservesTheRemainder() {
        val cases =
            listOf(
                "= EPsample" to RawLine.Header(LINE, "sample"),
                "@ sample" to RawLine.Thread(LINE, "sample"),
                "# sample" to RawLine.Note(LINE, "sample"),
                "* sample" to RawLine.Event(LINE, "sample"),
                "+ sample" to RawLine.Pin(LINE, "sample"),
                "? sample" to RawLine.Prompt(LINE, "sample"),
                "- [sample" to RawLine.Option(LINE, "sample"),
                "K | sample" to RawLine.Ledger(LINE, "sample"),
                "! sample" to RawLine.Notif(LINE, "sample"),
                "% IF sample" to RawLine.BranchOpen(LINE, "sample"),
                "% ENDsample" to RawLine.BranchClose(LINE, "sample"),
                "sample" to RawLine.Candidate(LINE, "sample"),
            )
        for ((input, expected) in cases) assertEquals(expected, Lexer.lex(input, LINE))
    }

    @Test
    fun spacesAndPartialPrefixesMatter() {
        assertNull(Lexer.lex("   ", LINE))
        assertEquals(RawLine.Thread(LINE, "Desk"), Lexer.lex("  @ Desk  \n", LINE))
        assertEquals(RawLine.Candidate(LINE, "#note"), Lexer.lex("#note", LINE))
        assertEquals(RawLine.Candidate(LINE, "%IF X"), Lexer.lex("%IF X", LINE))
        assertEquals(RawLine.Option(LINE, ""), Lexer.lex("- [   ", LINE))
        assertEquals(listOf(RawLine.Event(LINE, "  wait")), Lexer.lines("\n\n*   wait\r\n"))
    }

    private companion object {
        const val LINE = 3
    }
}
