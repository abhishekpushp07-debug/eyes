package studio.apps.chat.live

import kotlinx.collections.immutable.PersistentMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import studio.engine.director.DirectorState
import studio.engine.director.Receipt
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.kernel.ThreadId

/** The ticks of one conversation as the player sees them: read as soon as anybody has opened a message on her account. */
internal fun ChatPlayback.ticks(thread: ThreadId): Flow<DirectorState> = session.state.map { ticksAt(it, thread) }

internal fun ChatPlayback.ticksNow(thread: ThreadId): DirectorState = ticksAt(session.state.value, thread)

private fun ChatPlayback.ticksAt(
    frame: SessionState,
    thread: ThreadId,
): DirectorState {
    val state = project(frame)
    if (!owns(frame)) return state
    return state.copy(receipts = state.receipts.turnedBy { Watch.receipt(frame, thread, it) })
}

/** Asks [shown] only about a message that is not read yet. Where nobody reads along, the same map comes back. */
internal fun PersistentMap<Int, Receipt>.turnedBy(shown: (Int) -> Receipt?): PersistentMap<Int, Receipt> =
    entries.fold(this) { turned, (seq, receipt) ->
        if (receipt != Receipt.READ && shown(seq) == Receipt.READ) turned.putting(seq, Receipt.READ) else turned
    }
