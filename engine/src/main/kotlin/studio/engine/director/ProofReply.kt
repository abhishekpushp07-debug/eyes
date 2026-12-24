package studio.engine.director

import studio.engine.vm.CloseReason
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

/** A private plan for one bubble. It is never a session field or a signal before reveal. */
internal class ProofReply(
    val seq: Int,
    private val lost: Boolean,
) {
    fun delay(
        usual: Long,
        pace: Pace,
        math: PacingMath,
    ): Long =
        if (lost) {
            minOf(usual, math.scale(math.profile.minReadMs, pace))
        } else {
            maxOf(usual, math.scale(math.profile.maxReadMs, pace))
        }

    fun cue(thread: OpContext): Cue = Cue(if (lost) "proof.reject" else "proof.confirm", thread)
}

private class ReplyFrom(
    private val contact: ContactId,
    private val context: OpContext.InThread? = null,
) {
    fun match(event: Emit.ItemAdded): ProofReply? {
        if (event.context !is OpContext.InThread || (context != null && event.context != context)) return null
        val row = event.item as? Item.Bubble ?: return null
        return if (row.from == contact) ProofReply(row.seq, lost = context == null) else null
    }
}

/** A retry can only resolve by a successful presentation. A COMMIT can resolve either way. */
private fun Step.confirmation(
    event: Emit.Closed,
    pack: EpisodePack,
): ReplyFrom? {
    if (event.how != CloseReason.CHOSEN) return null
    val definition = pack.interactions.getOrNull(event.interaction) ?: return null
    if (definition.present != Presentation.PROOF || definition.resolve == Resolution.COMMIT) return null
    val source = world.pending.attempt(event.interaction).anchor ?: return null
    return ReplyFrom(source.contact, OpContext.InThread(source.thread))
}

internal fun Step.proofReply(pack: EpisodePack): ProofReply? {
    var expected: ReplyFrom? = null
    for (event in emits) {
        when (event) {
            is Emit.PatienceChanged -> expected = ReplyFrom(event.contact)
            is Emit.Closed -> if (expected == null) expected = confirmation(event, pack)
            is Emit.ItemAdded -> expected?.match(event)?.let { return it }
            is Emit.Opened -> if (expected != null) return null
            else -> Unit
        }
    }
    return null
}
