package studio.apps.chat.proof

import studio.engine.director.DirectorMode
import studio.engine.query.Pins
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Input

/** Everything that could be shown to a proof, given by the story or saved by hand. No option table is read. */
private fun Pins.pieces(index: Int): Sequence<Input.Present> =
    held.asSequence().map { Input.Present(index, it) } + saved.asSequence().map { Input.Present(index, it) }

internal fun Pins.piece(
    index: Int,
    key: String,
): Input.Present? = pieces(index).firstOrNull { it.pin.value == key }

/** The player holds nothing that this proof has not seen. */
internal fun Pins.spent(
    index: Int,
    shown: Set<String>,
): Boolean = pieces(index).all { it.pin.value in shown }

/** The phone rests on a question. A proof that was left can be asked for while another line waits to be sent. */
internal fun SessionState.readyForProof(): Boolean =
    status == SessionStatus.PLAYING && !director.locked && director.mode == DirectorMode.IDLE &&
        director.gate == null && interaction != null
