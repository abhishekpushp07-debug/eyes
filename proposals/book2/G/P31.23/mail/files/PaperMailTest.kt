package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.MailFixture
import studio.apps.files.doc.*
import studio.apps.files.doc.PapersA11y.Action
import studio.apps.files.doc.PapersA11y.Node
import studio.apps.files.scan.*

internal class PaperMailTest {
    private val words = PapersA11y.Lexicon("vide", "ajout", { "$it fermées" }) {
        when (it) {
            Action.OPEN_MAIL -> "Ouvrir"
            Action.SAVE -> "Enregistrer"
            Action.USE_AS_ANSWER -> "Répondre"
            else -> it.name
        }
    }
    private val sent = mutableListOf<Pair<LineTarget, LineAction>>()
    private val actions = object : LineActions {
        override fun available(target: LineTarget) = setOf(LineAction.SAVE, LineAction.ANSWER)
        override fun dispatch(target: LineTarget, action: LineAction) = sent.add(target to action)
    }
    private val host = PaperReadingHost(words, { error("Unexpected picture") }, actions)
    private val card = MailFixture("e1", "f1")
    private var opened = emptyList<Node>()

    private fun read(
        mail: MailFixture = card,
        answer: (() -> Boolean)? = mail::answer,
        current: () -> Boolean = { true },
    ) = host.mail(mail.forwarded, mail.sender, mail.date, mail.preview, open = {
        mail.open { doc ->
            val template = TemplateParams("mail", Margins(0, 0, 0, 0), FontRole.SERIF, Numbering.ROMAN)
            val layout = TemplateEngine(mapOf("mail" to template), TextHeight { _, _ -> 12 }).measure(doc, 200, 1f)
            val scan = ScanPage(ScanLines(doc, 1, emptyList()), null, false, actions)
            val page = ReaderView(1f, true).Page(scan)
            opened = host.document(listOf(page), layout, emptyMap(), current)
        }
        opened.isNotEmpty()
    }, save = mail::save, answer = answer, current = current).single()

    private fun Node.press(label: String) = actions.single { it.label == label }.invoke()

    @Test fun openingCardReadsLiteralNumbersAndRetiresOnlyTheCard() {
        val node = read()
        assertEquals(listOf("Transféré", "desk@example.invalid", "2000-01-01", "01. A", "vide"), node.utterances)
        assertEquals(listOf("Ouvrir", "Enregistrer", "Répondre"), node.actions.map { it.label })
        assertTrue(node.press("Ouvrir"))
        assertEquals(listOf(listOf("01.", " A"), listOf("vide"), listOf("(b)", " B"), listOf("01.", " A")),
            opened.map { it.utterances })
        assertFalse(node.press("Ouvrir"))
        assertFalse(node.press("Répondre"))
        assertTrue(opened.last().press("Répondre"))
        assertEquals(listOf(LineTarget("f1", 4) to LineAction.ANSWER), sent)
        assertTrue(card.sent.isEmpty())
    }

    @Test fun identicalPreviewsKeepExactEventAndRejectReentrantOrRepeatedAnswers() {
        val old = read()
        val other = MailFixture("e2", "f1")
        lateinit var live: Node
        live = read(other) {
            assertFalse(live.press("Répondre"))
            true
        }
        assertEquals(old.utterances, live.utterances)
        assertFalse(old.press("Répondre"))
        assertTrue(live.press("Enregistrer"))
        assertTrue(live.press("Répondre"))
        assertFalse(live.press("Répondre"))
        assertTrue(card.sent.isEmpty())
        assertEquals(listOf(listOf("e2", "f1", "CARD", "SAVE"), listOf("e2", "f1", "CARD", "ANSWER")), other.sent)
        assertTrue(sent.isEmpty() && opened.isEmpty())
    }

    @Test fun missingOfferAndWithdrawnCardCannotAnswerOrOpen() {
        assertEquals(listOf("Ouvrir", "Enregistrer"), read(answer = null).actions.map { it.label })
        var shown = true
        val node = read { shown }
        shown = false
        assertFalse(node.press("Répondre"))
        shown = true
        assertFalse(node.press("Enregistrer"))
        assertFalse(node.press("Ouvrir"))
        assertTrue(card.sent.isEmpty() && opened.isEmpty())
    }

    @Test fun replacementDuringVisibilityCheckSurvivesAFalseResult() {
        lateinit var replacement: Node
        val old = read {
            replacement = read()
            false
        }
        assertFalse(old.press("Répondre"))
        assertTrue(replacement.press("Répondre"))
        assertEquals(listOf(listOf("e1", "f1", "CARD", "ANSWER")), card.sent)
    }
}
