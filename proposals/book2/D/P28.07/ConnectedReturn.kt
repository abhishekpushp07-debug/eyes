package studio.apps.calls

import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.Caption
import studio.apps.calls.screen.ConnectedCall
import studio.apps.calls.screen.connected
import studio.apps.calls.screen.matches
import studio.engine.session.CallFact.Position
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Connected
import studio.media.call.CallAudio
import studio.media.call.CallOccurrence

/** Independent director selection. Never fill in a missing line from either screen save. */
internal data class ConnectedSelection(
    val key: Key, val call: CallOccurrence, val bed: String?, val line: Line?,
) {
    data class Line(val id: String, val caption: Caption, val voice: String?)
}

/** Bind the selected, already revealed line to one P28.21 writer and the session's P28.12 output. */
internal class ConnectedReturn(
    private val selector: CallSelector,
    private val journal: Journal,
    private val audio: CallAudio,
    private val original: ConnectedSelection,
    private val current: () -> ConnectedSelection?,
) {
    private val key = original.key
    private val line = original.line
    private val host = RealInterruptions(selector, ::play) { _, _ -> } // A connected segment has no ringing actions.
    private data class Change(val before: Connected, val next: ConnectedSelection, val expected: Receipt)
    private var pending: Change? = null

    private fun ConnectedSelection.Line.valid() = id.isNotBlank() && caption.occurrence == key.open.id &&
        caption.words.isNotBlank() && voice?.isBlank() != true

    fun recover(saved: Save, clock: () -> Long): Visit? {
        val state = saved.state as? Connected ?: return null
        if (key.offer != null || saved.lineId != line?.id || state.speaking != line?.caption?.speaker) return null
        if (line != null && !line.valid()) return null
        return host.recover(key, saved, journal, clock)
    }

    /** Run the director's reveal only after the last active tick and confirmed silence. */
    fun advance(visit: Visit, reveal: () -> Unit): ConnectedReturn? {
        val paused = visit.pauseConnected(host, key) ?: return null
        val state = paused.frame.state as? Connected ?: return null
        if (paused.revision >= Long.MAX_VALUE - 2 || current() != original || journal.selected() != paused ||
            selector.call != state || !selector.matches(key.open)) return null
        reveal()
        val next = current() ?: return null
        val row = next.line ?: return null
        if (next != original.copy(line = row) || row.id == line?.id || !row.valid()) return null
        val position = state.copy(speaking = row.caption.speaker)
        val frame = paused.frame.copy(state = position, lineId = row.id)
        val moved = paused.copy(frame = frame, revision = paused.revision + 1)
        if (selector.call != state || !selector.matches(key.open)) return null
        val change = Change(state, next, moved)
        val confirmed = journal.replace(paused, moved)
        pending = change
        if (!confirmed) return null
        return reconcile()
    }

    /** A lost write reply can leave the selector one speaker behind. Never repeat reveal or replace. */
    fun reconcile(): ConnectedReturn? {
        val change = pending ?: return null
        pending = null // Both lookups can synchronously call back, even on a same-speaker transition.
        val (before, next, expected) = change
        if (current() != next || journal.selected() != expected || current() != next ||
            selector.call != before || !selector.matches(key.open)) {
            pending = change
            return null
        }
        selector.accept(Position(key.open.id, before.elapsedMs, next.line?.caption?.speaker))
        return ConnectedReturn(selector, journal, audio, next, current)
    }

    private fun selected(frame: Save): Boolean {
        if (current() != original) return false
        val receipt = journal.selected() ?: return false
        return receipt.status == Status.Active && receipt.key == key && receipt.frame == frame &&
            selector.call == frame.state && selector.matches(key.open)
    }

    private fun play(frame: Save?): Boolean {
        if (frame == null) return audio.pause(original.call)
        if (!selected(frame) || !audio.resumeConnected(original.call, original.bed, line?.voice)) return false
        if (selected(frame)) return true
        audio.pause(original.call)
        return false
    }

    fun screen(visit: Visit): ConnectedCall? {
        if (!visit.matches(host, key) || !selected(host.save ?: return null) || !visit.matches(host, key)) return null
        return selector.connected(key.open, listOfNotNull(line?.caption))
    }
}
