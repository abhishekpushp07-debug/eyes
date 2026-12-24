package studio.apps.chat

import studio.apps.chat.proof.ProofFeedback
import studio.apps.chat.proof.ReplyCue
import studio.apps.chat.proof.ReplyTiming
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ProofFeedbackTest {
    private val feedback = ProofFeedback(ReplyTiming(NORMAL, CAUGHT, QUICK))

    @Test
    fun holdAndCueOnlyOnTheFirstReply() {
        assertEquals(CAUGHT, feedback.prepare(closed = true, patienceLost = false))
        assertEquals(ReplyCue.QuietConfirm, feedback.onFirstReply())
        assertEquals(ReplyCue.Silent, feedback.onFirstReply())
        assertEquals(NORMAL, feedback.prepare(closed = false, patienceLost = false))
        assertEquals(ReplyCue.Silent, feedback.onFirstReply())
    }

    @Test
    fun losingTheLastPipCannotTriggerConfirmation() {
        for (closed in listOf(false, true)) {
            assertEquals(QUICK, feedback.prepare(closed, patienceLost = true))
            assertEquals(ReplyCue.Reject, feedback.onFirstReply())
        }
    }

    private companion object {
        const val NORMAL = 200L
        const val CAUGHT = 500L
        const val QUICK = 80L
    }
}
