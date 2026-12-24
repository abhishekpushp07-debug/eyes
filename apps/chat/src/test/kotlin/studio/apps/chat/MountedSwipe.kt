package studio.apps.chat

import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.InteractionScope
import studio.apps.chat.composer.projectInteraction
import studio.apps.chat.gesture.SwipeAxis
import studio.apps.chat.gesture.SwipeReply
import studio.apps.chat.proof.ProofAnchor
import studio.apps.chat.proof.ProofAttachment
import studio.apps.chat.proof.ProofFlow
import studio.apps.chat.proof.ProofStage
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

private const val TRIGGER_DP = 56f
private const val TRAVEL_DP = 64f

/** Exercise the same release, cancellation and edge gesture used by the live conversation. */
internal fun mountedSwipe(
    session: SessionState,
    thread: ThreadId,
    item: Item.Bubble,
    outgoing: Boolean,
    controller: ProofAttachment?,
) {
    val current = session.interaction
    val request = BottomRequest(thread)

    fun project(
        priorRevealed: Boolean,
        limit: Int,
    ): BottomKind {
        val scope = InteractionScope(thread, priorRevealed, limit)
        return request
            .projectInteraction(scope, { current }) { error("Proof must not select a reply") }
            .request
            .resolve()
    }

    val anchor = current?.anchor?.takeIf { it.thread == thread }
    check(session.view.items(OpContext.InThread(thread)).any { it.seq == item.seq })
    check(project(false, session.view.revealed) != BottomKind.PROOF)
    val kind = project(true, session.view.revealed)
    val proof =
        if (anchor == null) {
            check(kind != BottomKind.PROOF)
            null
        } else {
            check(project(true, anchor.seq.dec()) != BottomKind.PROOF)
            check(kind == BottomKind.PROOF)
            ProofAnchor(current.index.toString(), anchor.seq.toString())
        }
    check((controller == null) == (proof == null))
    exerciseGesture(item, outgoing, controller, proof)
}

private fun exerciseGesture(
    item: Item.Bubble,
    outgoing: Boolean,
    controller: ProofAttachment?,
    proof: ProofAnchor?,
) {
    val preview = ProofFlow()
    var replies = NONE
    var ticks = NONE
    val sign = if (outgoing) -UNIT_SIGN else UNIT_SIGN
    val swipe =
        SwipeReply(outgoing, { ticks++ }) {
            replies++
            if (controller == null) preview.swipe(item.seq.toString(), null) else check(controller.swipe(item.seq))
        }
    swipe.begin(true)
    check(swipe.move(sign * TRAVEL_DP, FLAT) == SwipeAxis.LIST)
    swipe.end()
    check(ticks == NONE && replies == NONE)
    swipe.begin(false)
    swipe.move(sign * TRIGGER_DP, FLAT)
    swipe.end(cancelled = true)
    check(ticks == ONCE && replies == NONE && (controller == null || controller.stage == ProofStage.Idle))
    swipe.begin(false)
    check(swipe.move(sign * TRIGGER_DP, FLAT) == SwipeAxis.BUBBLE)
    swipe.move(sign * TRAVEL_DP, FLAT)
    swipe.end()
    swipe.end()
    check(ticks == TWICE && replies == ONCE)
    if (controller != null) {
        check(controller.stage == ProofStage.Picking(item.seq.toString(), checkNotNull(proof)))
        check(preview.stage == ProofStage.Idle)
    } else {
        check(preview.stage == ProofStage.Preview(item.seq.toString()))
        preview.dismiss()
        check(preview.stage == ProofStage.Idle)
    }
}

private const val UNIT_SIGN = 1f
private const val NONE = 0
private const val FLAT = 0f
private const val TWICE = 2
private const val ONCE = 1
