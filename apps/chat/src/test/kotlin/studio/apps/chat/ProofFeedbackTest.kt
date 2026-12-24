package studio.apps.chat

import studio.apps.chat.composer.proofFeedback
import studio.engine.director.Cue
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ProofFeedbackTest {
    private val thread = OpContext.InThread(ThreadId("desk"))

    @Test
    fun onlyOneReleasedConfirmationPlaysAndTheFollowingMessagesAddNothing() {
        val signals = sequence("message.incoming", "proof.confirm", "message.incoming")
        assertEquals(listOf("ui.right", "confirm"), signals)
        assertEquals(emptyList(), sequence("message.incoming", "message.incoming"))
    }

    @Test
    fun aPatienceLossIsOnlyOneRejectionEvenWhenTheQuestionCloses() {
        assertEquals(listOf("reject"), sequence("proof.reject", "message.incoming"))
        assertEquals(emptyList(), sequence("proof", "proof.closed", "proof.near"))
    }

    private fun sequence(vararg releases: String): List<String> {
        val events = mutableListOf<String>()
        for (id in releases) Cue(id, thread).proofFeedback(thread, true, events::add)
        return events
    }
}
