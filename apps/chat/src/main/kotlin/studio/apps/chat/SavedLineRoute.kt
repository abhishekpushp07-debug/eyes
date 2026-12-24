package studio.apps.chat

import kotlinx.coroutines.flow.first
import studio.apps.chat.gesture.MessageTarget
import studio.engine.query.Selectors

/** The title selector omits carried pins, missing rows and unrevealed items. Never accept fallback. */
internal suspend fun ChatLinks.savedLine(
    target: MessageTarget,
    current: Selectors,
): ChatDestination? {
    val held = current.pins.first().saved
    if (held.none { it.thread == target.thread && it.seq.toLong() == target.seq }) return null
    return route(target.thread, target.seq)?.takeIf { it.route.at == target.seq }
}
