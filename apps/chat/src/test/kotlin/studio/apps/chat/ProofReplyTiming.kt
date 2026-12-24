package studio.apps.chat

import studio.apps.chat.composer.proofFeedback
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.OpContext
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The gesture suite checks instant playback. Repeat only its first question with ordinary reply timing. */
internal fun ProofPacks.checkReplyTiming(
    accepted: List<Input>,
    declined: List<Input>,
    unlisted: List<Input>,
) {
    val caught = timing(accepted)
    val ordinary = timing(declined)
    val quick = timing(unlisted)
    assertTrue(assertNotNull(caught.typing) > assertNotNull(ordinary.typing))
    assertTrue(assertNotNull(ordinary.typing) > assertNotNull(quick.typing))
    assertEquals(listOf("proof.confirm" to assertNotNull(caught.firstReply)), caught.cues)
    assertEquals(listOf("ui.right", "confirm"), caught.signals)
    assertNotNull(ordinary.firstReply)
    assertTrue(ordinary.cues.isEmpty())
    assertTrue(ordinary.signals.isEmpty())
    assertEquals(listOf("reject"), quick.signals)
    assertEquals(listOf("proof.reject" to assertNotNull(quick.firstReply)), quick.cues)
}

private fun ProofPacks.timing(inputs: List<Input>): ReplyTrace {
    val trace = ReplyTrace()
    play { session ->
        for (input in inputs.dropLast(TERMINAL_ANSWER)) {
            session.intent(Intent.Play(input))
            settle(session)
        }
        session.intent(Intent.SetPace(Pace.NORMAL))
        advance(REPLY_START)
        trace.observe(this, session)
        session.intent(Intent.Play(inputs.last()))
        settle(session)
    }
    return trace
}

private class ReplyTrace {
    var typing: Long? = null
    var firstReply: Long? = null
    val cues = mutableListOf<Pair<String, Long>>()
    val signals = mutableListOf<String>()

    fun observe(
        clock: ProofTime,
        session: TitleSession,
    ) {
        val initial = session.state.value
        val anchor = assertNotNull(initial.interaction?.anchor)
        val context = OpContext.InThread(anchor.thread)
        val start = clock.nowMs
        clock.observe(session.cues) {
            it.proofFeedback(context, true, signals::add)
            if (it.context == context && it.id.startsWith("proof.")) cues += it.id to (clock.nowMs - start)
        }
        clock.observe(session.state) { frame ->
            val elapsed = clock.nowMs - start
            if (typing == null && context in frame.director.typing) typing = elapsed
            val row = frame.view.items(context).lastOrNull()
            if (firstReply == null && row is Item.Bubble && row.seq > initial.view.revealed) firstReply = elapsed
        }
    }
}

private const val TERMINAL_ANSWER = 1
private const val REPLY_START = 0L
