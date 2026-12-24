package studio.script.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class EvidenceStringsTest {
    private val words = Lexicons.defaults

    @Test
    fun actionsRemainNeutralAndDistinct() {
        assertEquals("Earlier message", words.text(LexKeys.CHAT_EARLIER_MESSAGE))
        assertEquals("Save as evidence", words.text(LexKeys.EVIDENCE_SAVE))
        assertEquals("Use as answer", words.text(LexKeys.EVIDENCE_USE))
        assertEquals("Show source", words.text(LexKeys.EVIDENCE_SOURCE))
        assertEquals("Shown to", words.text(LexKeys.EVIDENCE_SHOWN_TO))
        assertEquals("Attach evidence", words.text(LexKeys.EVIDENCE_ATTACH))
        assertEquals("Show options", words.text(LexKeys.DECISION_SHOW_OPTIONS))
        assertEquals("Need a nudge?", words.text(LexKeys.HINT_LINK))
        assertNotEquals(words.text(LexKeys.EVIDENCE_EMPTY), words.text(LexKeys.EVIDENCE_NO_MATCHES))
    }

    @Test
    fun announcementsPreserveUserTextAndProvideContext() {
        val label = "Note {count} $5"
        assertEquals("Saved as evidence: $label", words.text(LexKeys.EVIDENCE_SAVED, "title" to label))
        assertEquals("Show to A", words.text(LexKeys.EVIDENCE_SHOW_TO, "name" to "A"))
        assertEquals("Evidence items: 60", words.text(LexKeys.EVIDENCE_PICKER_COUNT, "count" to "60"))
        assertEquals("Hints remaining: 0", words.text(LexKeys.HINT_REMAINING, "count" to "0"))
    }

    @Test
    fun proofCopyDoesNotRevealAnOutcome() {
        val forbidden = Regex("""\b(correct|wrong|right answer|try again)\b""", RegexOption.IGNORE_CASE)
        val keys =
            listOf(
                LexKeys.PROOF_NO_CHALLENGE,
                LexKeys.PROOF_STRIP,
                LexKeys.EVIDENCE_ALREADY_SHOWN,
                LexKeys.DECISION_TRIED,
                LexKeys.HINT_TITLE,
                LexKeys.EVIDENCE_LIMIT,
                LexKeys.EVIDENCE_PICKER_TITLE,
                LexKeys.EVIDENCE_PICKER_SEARCH,
            )
        for (key in keys) {
            val text = words.text(key)
            assertTrue(text.isNotBlank())
            assertNotEquals("<$key>", text)
            assertFalse(forbidden.containsMatchIn(text), key)
        }
    }
}
