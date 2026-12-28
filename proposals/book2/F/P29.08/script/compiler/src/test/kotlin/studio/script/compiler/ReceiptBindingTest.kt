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

class ReceiptBindingTest {
    private val ref = SourceRef("sample", 1)
    private val player = ContactId("self")
    private val line = Line(player, "An outgoing message")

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
}
