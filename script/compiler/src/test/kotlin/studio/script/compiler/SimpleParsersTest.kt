package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.RawPin
import studio.script.compiler.parse.SimpleParsers
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class SimpleParsersTest {
    @Test
    fun keepsMiddleDotsAndExtraPipesInDescriptions() {
        val lines = Lexer.lines(Fixtures.read(FILE))
        val second = lines.filterIsInstance<RawLine.Pin>().single { it.text.startsWith("P02 ") }
        val pin = assertNotNull(SimpleParsers.pin(second, FILE).getOrNull())
        assertEquals("P02", pin.id)
        assertEquals(DOTS, pin.desc.count { it == '·' })
        val line = RawLine.Pin(LINE, "ID | title | text | detail")
        assertEquals(RawPin("ID", "title", "text | detail"), SimpleParsers.pin(line, FILE).getOrNull())
    }

    @Test
    fun rejectsIncompletePins() {
        val problem = SimpleParsers.pin(RawLine.Pin(LINE, "ID | title"), FILE).problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_PIN, problem.code)
        assertEquals(SourceRef(FILE, LINE), problem.ref)
    }

    @Test
    fun readsEveryAnswerWithoutChangingTheText() {
        val body = "When [1] met [2], [3] [4] [5] [6] [7] [8]"
        val line = Lexer.lex("K | $body", LINE) as RawLine.Ledger
        val result = SimpleParsers.ledger(line)
        assertEquals(body, result.text)
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8"), result.answers)
    }

    @Test
    fun tagsOnlyArtNotesAndPreservesOtherText() {
        val note = SimpleParsers.note(Lexer.lex("# ART: a newspaper cutting", LINE) as RawLine.Note)
        assertTrue(note.isArt)
        assertEquals("ART: a newspaper cutting", note.text)
        assertFalse(SimpleParsers.note(RawLine.Note(LINE, "hint")).isArt)
        assertEquals("ring", SimpleParsers.notification(RawLine.Notif(LINE, "ring")))
        assertEquals("pause", SimpleParsers.event(RawLine.Event(LINE, "pause")))
    }

    private companion object {
        const val FILE = "titles/tareekh/seasons/s1/e1.txt"
        const val LINE = 4
        const val DOTS = 4
    }
}
