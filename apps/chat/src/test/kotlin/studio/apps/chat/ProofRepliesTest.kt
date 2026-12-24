package studio.apps.chat

import studio.apps.chat.composer.proofFeedback
import studio.engine.director.Cue
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class ProofRepliesTest {
    @Test
    fun hiddenReplacedAndOrdinaryRepliesStayQuiet() {
        val thread = OpContext.InThread(ThreadId("direct"))
        val other = OpContext.InThread(ThreadId("another"))
        val events = mutableListOf<String>()
        val confirm = Cue("proof.confirm", thread)
        val reject = Cue("proof.reject", thread)
        confirm.proofFeedback(other, true, events::add)
        reject.proofFeedback(thread, false, events::add)
        Cue("message.incoming", thread).proofFeedback(thread, true, events::add)
        assertTrue(events.isEmpty())
        confirm.proofFeedback(thread, true, events::add)
        assertEquals(listOf("ui.right", "confirm"), events)
        reject.proofFeedback(thread, true, events::add)
        assertEquals(listOf("ui.right", "confirm", "reject"), events)
    }
}
