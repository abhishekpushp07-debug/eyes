package studio.engine.director

import studio.engine.vm.Emit

internal fun Playback.publishItem(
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
    val focused = current.focus == context && !current.locked
    val response = if (focused && stage?.containsKey("cue") != true) reply?.cue(context) else null
    cueBus.publish(response ?: signals.cue, current.mode == DirectorMode.PAUSED)
}
