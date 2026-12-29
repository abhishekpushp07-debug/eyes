package studio.apps.calls

import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.Caption
import studio.apps.calls.screen.ConnectedCall
import studio.apps.calls.screen.connected
import studio.apps.calls.screen.matches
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

    fun recover(saved: Save, clock: () -> Long): Visit? {
        val state = saved.state as? Connected ?: return null
        if (key.offer != null || saved.lineId != line?.id || state.speaking != line?.caption?.speaker) return null
        if (line != null && (line.caption.occurrence != key.open.id || line.caption.words.isBlank() ||
                line.voice?.isBlank() == true)) return null
        return host.recover(key, saved, journal, clock)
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
