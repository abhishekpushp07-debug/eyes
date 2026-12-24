package studio.engine.vm

import studio.engine.world.Item
import studio.engine.world.ProofAnchor
import studio.engine.world.World
import studio.kernel.Fold
import studio.script.model.Lexicons
import studio.script.model.ir.Anchor
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

/** Bind once at Ask. Later messages, including previous brush-offs, cannot move the anchor. */
internal fun World.proofAnchor(anchor: Anchor?): ProofAnchor? {
    val thread =
        when (anchor) {
            is Anchor.ByText -> anchor.thread
            is Anchor.LastFromContact -> anchor.thread
            null -> (context as? OpContext.InThread)?.id ?: return null
        }
    val state = threads[thread] ?: return null
    val fragment = (anchor as? Anchor.ByText)?.fragment?.let(Fold::normalize)
    val line =
        state.items.lastOrNull {
            it is Item.Bubble && it.from != player && it.matchesAnchor(fragment)
        } as? Item.Bubble
    val sender = line?.from ?: state.members.singleOrNull { it != player } ?: return null
    return ProofAnchor(thread, line?.seq, sender)
}

private fun Item.Bubble.matchesAnchor(fragment: String?): Boolean =
    fragment == null || fragment in Fold.normalize(searchableText())

internal fun Item.Bubble.searchableText(): String =
    when (val data = body) {
        is Body.Text -> data.text
        is Body.Doc -> data.name
        is Body.Forward -> data.what
        is Body.Media -> listOfNotNull(data.description(), data.caption, data.transcript).joinToString(" ")
    }

private fun Body.Media.description(): String {
    val duration = seconds ?: return kind
    if (kind != "voice") return kind
    val remainder = (duration % MINUTE).toString().padStart(DIGITS, '0')
    return "voice note ${duration / MINUTE}:$remainder"
}

internal fun Execution.proofReply(
    anchor: ProofAnchor,
    text: String?,
    fallback: String,
) {
    val line = text ?: world.lexicon[fallback] ?: Lexicons.defaults.text(fallback)
    val context = world.context
    val destination = OpContext.InThread(anchor.thread)
    if (destination != context) world = world.copy(context = destination)
    bubble(Op.Say(anchor.contact, Body.Text(line)))
    if (destination != context) world = world.copy(context = context)
}

private const val MINUTE = 60
private const val DIGITS = 2
