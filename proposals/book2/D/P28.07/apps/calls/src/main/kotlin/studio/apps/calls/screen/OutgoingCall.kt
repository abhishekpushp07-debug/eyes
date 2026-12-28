package studio.apps.calls.screen

import studio.engine.director.CallTiming
import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Dialing

/** A later missed notification need not belong to this call. */
internal fun CallSelector.matches(open: Open): Boolean {
    val row = callLog().entries.lastOrNull { it.kind == Kind.Incoming || it.kind == Kind.Outgoing }
    return row != null && row.id == open.id && row.contact == open.contact && row.kind == open.kind &&
        row.storyMs == open.time && row.staged == open.staged
}

internal enum class Surface { Screen, Chip, Locked }

internal data class OutgoingCall(val contact: String, val status: String, val surface: Surface) {
    val endEnabled = false
}

/** Start ringback after dialing. A MoveOn advances the script without clearing the call. */
internal fun CallSelector.outgoing(
    open: Open,
    ringback: CallTiming?,
    calling: String,
    ringing: String,
    surface: Surface,
): OutgoingCall? {
    if (open.kind != Kind.Outgoing || call !is Dialing || !matches(open) || surface == Surface.Locked) return null
    if (ringback?.writtenDurationSec != null) return null
    return OutgoingCall(open.contact, if (ringback == null) calling else ringing, surface)
}
