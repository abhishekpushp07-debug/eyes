package studio.engine.director

import studio.engine.vm.Emit
import studio.engine.world.Ctx

internal fun Playback.revealItem(
    event: Emit.ItemAdded,
    reply: ProofReply?,
) {
    val (ctx, item) = event
    check(item.seq == current.revealed.inc())
    typingMs = ZERO_MS
    dots.reveal(ctx, item)
    receipts.reveal(ctx, item, current.pace)
    current =
        current.copy(
            revealed = item.seq,
            typing = dots.active,
            receipts = receipts.states,
            scene = current.scene?.completeBeats(),
            threadBeats = null,
        )
    previous = item
    watching = null
    target = null
    publishItem(event, reply)
    skipping = false
}

private fun Playback.publishItem(
    event: Emit.ItemAdded,
    reply: ProofReply?,
) {
    val context = event.context
    val batch = title.banners(context, event.item)
    if (batch.isNotEmpty()) current = current.copy(notices = current.notices.addingAll(batch))
    val stage = event.pc?.let { pack.direction["stage.$it"] }
    val signals = title.signals(context, event.item, current.focus, stage, lastContext != context)
    lastContext = context
    if (signals.tension != null || signals.ambient != null) {
        current =
            current.copy(
                tension = signals.tension ?: current.tension,
                ambient = signals.ambient ?: current.ambient,
            )
    }
    val response = responseCue(context, reply, stage?.containsKey("cue") == true)
    cueBus.publish(response ?: signals.cue, current.mode == DirectorMode.PAUSED)
}

private fun Playback.responseCue(
    context: Ctx,
    reply: ProofReply?,
    overridden: Boolean,
): Cue? {
    if (current.focus != context || current.locked || overridden) return null
    return reply?.cue(context)
}
