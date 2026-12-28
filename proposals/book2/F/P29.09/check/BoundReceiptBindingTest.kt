package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.BoundReceipts
import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.bind.ReceiptBinding

/** Host test only. The Android module never depends on the compiler. */
internal class BoundReceiptBindingTest {
    @Test fun validatedStatesMapToTheExistingChatVocabulary() {
        val player = ContactId("self")
        val line = ReceiptBinding.Line(player, "Synthetic outgoing line")
        for (state in ReceiptBinding.State.entries) {
            val result = ReceiptBinding.bind(SourceRef("sample", 1), player, line, true, state.name.lowercase(), 123)
            val receipt = assertNotNull(result.getOrNull())
            val target = Receipt.valueOf(receipt.state.name)
            val binding = BoundReceipts.Binding("row", StoryInstant(0), target, receipt.delayMs)
            val row = assertNotNull(BoundReceipts.open(binding, 0))
            row.advance(123, StoryInstant(1), false, true, false) { true }
            assertEquals(state.name, row.status.name)
        }
    }
}
