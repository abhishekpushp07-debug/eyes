package studio.engine.director

import studio.engine.vm.Emit
import studio.engine.world.Ctx

internal fun Playback.publishItem(
    event: Emit.ItemAdded,
    reply: ProofReply?,
) {
    val context = event.context
    val batch = title.banners(context, event.item, here)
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
