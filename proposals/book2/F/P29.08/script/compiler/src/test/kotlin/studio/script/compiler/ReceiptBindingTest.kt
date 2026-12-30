package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.ReceiptBinding
import studio.script.compiler.bind.ReceiptBinding.Line
import studio.script.compiler.bind.ReceiptBinding.Receipt
import studio.script.compiler.bind.ReceiptBinding.State
import studio.script.model.ir.OptionDef

class ReceiptBindingTest {
    private val ref = SourceRef("sample", 1)
    private val player = ContactId("self")
    private val line = Line(player, "An outgoing message")

    @Test fun resolvedSpeechDistinguishesSkipSilenceAndZero() {
        val options = listOf(
            OptionDef("Send", say = "Send"),
            OptionDef("Silent"),
            OptionDef("Quote", say = "A different message"),
            OptionDef("Empty", say = " "),
        )
        fun selected(index: Int?) = ReceiptBinding.optionLine(player, options, index)
        assertEquals(Line(player, "Send"), selected(0))
        assertEquals(Line(player, "A different message"), selected(2))
        assertEquals(Outcome.Ok(Receipt(State.READ, 0)), ReceiptBinding.bind(ref, player, selected(0), true, "read"))
        for (index in listOf(null, -1, 1, 3, options.size, Int.MAX_VALUE)) {
            val absent = selected(index)
            assertNull(absent)
            assertEquals(Outcome.Ok(null), ReceiptBinding.bind(ref, player, absent, true, null))
            val result = ReceiptBinding.bind(ref, player, absent, true, "read")
            assertEquals("BIND_RECEIPT_NO_LINE", result.problemsOrEmpty().single().message)
        }
    }

    @Test fun quotedOptionUsesTheSameReceiptRulesAsMainSpeech() {
        val quoted = OptionDef("Reply", say = "Outgoing")
        val sent = ReceiptBinding.optionLine(player, listOf(quoted), 0)
        val result = ReceiptBinding.bind(ref, player, sent, false, "read")
        assertEquals("BIND_RECEIPT_NO_TICKS", result.problemsOrEmpty().single().message)
        val mismatch = ReceiptBinding.bind(
            ref, player, sent, true, "sent", 15, listOf("LEI\u0301DO."), mapOf("leído" to State.READ),
        )
        assertEquals(Receipt(State.SENT, 15), mismatch.getOrNull())
        assertEquals("BIND_RECEIPT_MISMATCH", mismatch.problemsOrEmpty().single().message)
    }

    @Test fun defaultsAndBoundStates() {
        assertEquals(Outcome.Ok(null), ReceiptBinding.bind(ref, player, null, false, null))
        for (state in State.entries) {
            val result = ReceiptBinding.bind(ref, player, line, true, state.name.lowercase(), 250)
            assertEquals(Outcome.Ok(Receipt(state, 250)), result)
        }
    }

    @Test fun missingSpeechAndIncomingMessagesAreRejected() {
        for (sent in listOf(null, Line(player, " "))) {
            val result = ReceiptBinding.bind(ref, player, sent, true, "read")
            assertEquals("BIND_RECEIPT_NO_LINE", result.problemsOrEmpty().single().message)
        }
        val incoming = Line(ContactId("peer"), "Incoming")
        val result = ReceiptBinding.bind(ref, player, incoming, true, "sent")
        assertEquals("BIND_RECEIPT_NOT_PLAYER", result.problemsOrEmpty().single().message)
    }

    @Test fun skinAndDelayChecksPrecedeEmission() {
        val result = ReceiptBinding.bind(ref, player, line, false, "read")
        assertEquals("BIND_RECEIPT_NO_TICKS", result.problemsOrEmpty().single().message)
        assertNull(ReceiptBinding.bind(ref, player, line, true, "sent", -1).getOrNull())
        assertNull(ReceiptBinding.bind(ref, player, line, true, "other").getOrNull())
    }

    @Test fun onlyAConflictingWholePhraseWarnsAndPreservesTheBinding() {
        fun check(text: String) = ReceiptBinding.bind(
            ref, player, line, true, "sent", narration = listOf(text),
            words = mapOf("read" to State.READ, "sent" to State.SENT),
        )
        assertEquals(Outcome.Ok(Receipt(State.SENT, 0)), check("Sent. Unread."))
        val result = check("READ.")
        assertEquals(Receipt(State.SENT, 0), result.getOrNull())
        val warning = result.problemsOrEmpty().single()
        assertEquals(Severity.WARNING, warning.severity)
        assertEquals(ref, warning.ref)
    }

    @Test fun equivalentUnicodeSpellingsMatchInEitherDirectionWithoutStrippingAccents() {
        fun warnings(phrase: String, beat: String) = ReceiptBinding.bind(
            ref, player, line, true, "sent", narration = listOf(beat), words = mapOf(phrase to State.READ),
        ).problemsOrEmpty().map { it.message }

        val mismatch = listOf("BIND_RECEIPT_MISMATCH")
        assertEquals(mismatch, warnings("leído", "LEI\u0301do."))
        assertEquals(mismatch, warnings("lei\u0301do", "Leído."))
        assertEquals(emptyList(), warnings("leído", "leido."))
        assertEquals(emptyList(), warnings("leído", "lei\u0301dox"))
    }

    @Test fun supplementaryLettersAndDigitsAreNotWordBreaks() {
        fun warnings(prefix: String) = ReceiptBinding.bind(
            ref, player, line, true, "sent",
            narration = listOf(prefix + "e\u0301"), words = mapOf("é" to State.READ),
        ).problemsOrEmpty().size

        assertEquals(0, warnings("\uD801\uDC00"))
        assertEquals(0, warnings("\uD835\uDFCE"))
        assertEquals(1, warnings("\uD83D\uDE00"))
    }
}
