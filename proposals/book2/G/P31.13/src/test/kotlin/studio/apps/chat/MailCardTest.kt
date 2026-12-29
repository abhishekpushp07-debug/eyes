package studio.apps.chat

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.media.MailCard
import studio.apps.chat.media.MailCard.Action
import studio.apps.chat.media.MailCard.Line
import studio.apps.chat.media.MailCard.Surface
import studio.apps.chat.media.MailCard.Target
import studio.script.model.ir.Document
import studio.script.model.ir.Para

class MailCardTest {
    private val body = listOf(Line("01. a", "01."), Line("(b) b", "(b)"), Line("01. c", "01."), Line("iv) d", "iv)"))
    private fun bind(lines: List<Line> = body) =
        MailCard.bind("e", "f", "x+y@example.invalid", "2000-01-01", "label", lines)
    private val card = requireNotNull(bind())

    @Test fun forwardedCardOpensFourOriginalLiteralTokens() {
        assertEquals("label", card.forwarded)
        assertFalse(card.bubbleTail)
        assertEquals("x+y@example.invalid", card.sender)
        assertEquals("2000-01-01", card.date)
        assertEquals(listOf("01. a", "(b) b"), card.preview)
        val opened = mutableListOf<Document>()
        card.open(opened::add)
        val document = opened.single()
        assertEquals("mail", document.template)
        assertEquals("f", document.id)
        assertEquals(card.sender, document.meta.sender)
        assertEquals(card.date, document.meta.received)
        val lines = document.pages.single().blocks.map { it as Para }
        assertEquals(body.map { it.number }, lines.map { it.number })
        assertEquals(body.map { it.source }, lines.map { it.number.orEmpty() + it.lines.single() })
        assertEquals(listOf(1, 2, 3, 4), document.indexedLines().map { it.index })
    }

    @Test fun searchTreatsAddressPunctuationLiterally() {
        assertTrue(card.matchesAddress(" X+Y@EXAMPLE "))
        assertTrue(card.matchesAddress("@example.invalid"))
        assertFalse(card.matchesAddress("x-y"))
        assertFalse(card.matchesAddress(" "))
    }

    @Test fun saveAndAnswerAreOfferedToTheActiveHostWithExactIdentities() {
        val sent = mutableListOf<Pair<Target, Action>>()
        for (surface in Surface.entries) for (action in Action.entries) {
            assertTrue(card.perform(surface, action) { t, a -> sent.add(t to a) })
            assertEquals(Target("e", "f", surface) to action, sent.last())
        }
        assertEquals(4, sent.size)
        assertFalse(card.perform(Surface.CARD, Action.ANSWER) { _, _ -> false })
    }

    @Test fun blankAndShortPreviewsDoNotSkipOrInventLines() {
        val lines = mutableListOf(Line(""), Line("x"), Line("y"))
        val bound = requireNotNull(bind(lines))
        lines.clear()
        assertEquals(listOf("", "x"), bound.preview)
        bound.open { assertEquals(listOf("", "x", "y"), it.indexedLines().map { line -> line.text }) }
        assertEquals(listOf("z"), bind(listOf(Line("z")))?.preview)
        assertTrue(requireNotNull(bind(emptyList())).preview.isEmpty())
    }

    @Test fun invalidTagsNeverGenerateNewNumberingOrMergeSourceLines() {
        assertNull(bind(listOf(Line("1. a", "2."))))
        assertNull(bind(listOf(Line("auto x", "auto"))))
        assertNull(bind(listOf(Line("a\nb"))))
        assertNull(MailCard.bind("e", "f", " ", "d", "f", body))
        assertEquals(listOf("auto x"), bind(listOf(Line("auto x")))?.preview)
    }
}
