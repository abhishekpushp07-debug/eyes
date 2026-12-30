package studio.apps.calls

import kotlin.coroutines.cancellation.CancellationException
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.Caption
import studio.apps.calls.screen.ConnectedCall
import studio.apps.calls.screen.Input
import studio.apps.calls.screen.Offer
import studio.apps.calls.screen.connected
import studio.apps.calls.screen.matches
import studio.engine.session.CallFact.Position
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Connected
import studio.engine.session.CallState.Ringing
import studio.media.call.CallAudio
import studio.media.call.CallOccurrence
import studio.media.call.VoiceOwner
import studio.media.call.VoicePath

/** The director retains this performed ring outside the saves and keeps its occurrence for the answer. */
internal data class RingSelection(val key: Key, val call: CallOccurrence) {
    fun recover(
        selector: CallSelector, journal: Journal, audio: CallAudio, saved: Save, clock: () -> Long,
        current: () -> RingSelection?, afterDeath: Boolean = false, submit: (String, Input) -> Unit,
    ): Visit? {
        if (key.offer !is Offer.Performed || saved.state !is Ringing) return null
        var listener: CallAudio.Listener? = null

        fun live(): Boolean {
            if (current() != this) return false
            val owner = listener ?: return audio.canListenRing(call, incoming = true)
            return audio.ringing(call, owner)
        }

        val guarded = object : DeathJournal {
            override fun confirmedStopped() = (journal as? DeathJournal)?.confirmedStopped()
            override fun selected() = journal.selected()?.takeIf {
                if (it.status == Status.Spent) current() == this@RingSelection && audio.ringRetired(call)
                else live()
            }

            override fun replace(previous: Receipt, next: Receipt): Boolean {
                if (listener == null && previous.status == Status.Active && next.status == Status.Active &&
                    confirmedStopped() != previous) return false
                if (next.status != Status.Spent) return live() && journal.replace(previous, next)
                if (journal.selected() != previous || !live() || !audio.retireRing(call)) return false
                return try {
                    journal.replace(previous, next)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false // The store may have committed. Leave the ring retired and submit nothing.
                }
            }
        }

        fun play(frame: Save?): Boolean {
            if (frame == null) {
                val owner = listener ?: return false
                listener = null
                return audio.pause(call, owner)
            }
            listener = audio.listenRing(call)
            return listener != null
        }

        val host = RealInterruptions(selector, ::play, submit)
        return if (afterDeath) host.recoverAfterDeath(key, saved, guarded, clock)
        else host.recover(key, saved, guarded, clock)
    }
}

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
    private var listener: CallAudio.Listener? = null
    private var active: Receipt? = null

    // Keep the ordinary focus writer's clock and compare-and-replace. Fence its connected callbacks.
    private val focusJournal = object : DeathJournal {
        override fun confirmedStopped() = (journal as? DeathJournal)?.confirmedStopped()

        override fun selected(): Receipt? {
            val record = journal.selected() ?: return null
            val owner = listener ?: return record
            return record.takeIf { current() === original && audio.listening(original.call, owner) }
        }

        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (next.status == Status.Active) {
                val owner = listener
                val restarting = owner == null && previous.status == Status.Active
                if (restarting && confirmedStopped() != previous) return false
                if (current() !== original) return false
                if (owner == null && !audio.canListen(original.call)) return false
                if (restarting && !audio.holdsVoice(original.call)) return false
                if (owner != null && !audio.listening(original.call, owner)) return false
            }
            if (!journal.replace(previous, next)) return false
            active = next.takeIf { it.status == Status.Active }
            return true
        }
    }

    private fun ConnectedSelection.Line.valid() = id.isNotBlank() && caption.occurrence == key.open.id &&
        caption.words.isNotBlank() && voice?.isBlank() != true

    private fun matchesLine(saved: Save): Boolean {
        val state = saved.state as? Connected ?: return false
        return key.offer == null && saved.open == key.open && saved.lineId == line?.id &&
            state.speaking == line?.caption?.speaker && line?.valid() != false
    }

    fun recover(saved: Save, clock: () -> Long): Visit? {
        if (!matchesLine(saved) || current() !== original) return null
        return host.recover(key, saved, focusJournal, clock)?.takeIf { current() === original }
    }

    private fun voicePaused() = audio.canListen(original.call) && audio.holdsVoice(original.call)

    /** The supervisor must fence the writer and silence the exact Active revision independently. */
    fun recoverAfterDeath(saved: Save, clock: () -> Long): Visit? {
        if (!matchesLine(saved) || current() !== original || !voicePaused()) return null
        return host.recoverAfterDeath(key, saved, focusJournal, clock)?.takeIf {
            current() === original && voicePaused()
        }
    }

    private fun change(paused: Receipt, next: ConnectedSelection): Change? {
        val state = paused.frame.state as? Connected ?: return null
        val row = next.line ?: return null
        if (next != original.copy(line = row) || row.id == line?.id || !row.valid()) return null
        val position = state.copy(speaking = row.caption.speaker)
        val frame = paused.frame.copy(state = position, lineId = row.id)
        return Change(state, next, paused.copy(frame = frame, revision = paused.revision + 1))
    }

    /** Run the director's reveal only after the last active tick and confirmed silence. */
    fun advance(visit: Visit, reveal: () -> Unit): ConnectedReturn? {
        val paused = visit.pauseConnected(host, key) ?: return null
        if (paused.revision >= Long.MAX_VALUE - 2 || current() !== original || journal.selected() != paused ||
            current() !== original || journal.selected() != paused || selector.call != paused.frame.state ||
            !selector.matches(key.open) || !voicePaused()) return null
        reveal()
        val change = change(paused, current() ?: return null) ?: return null
        if (selector.call != change.before || !selector.matches(key.open) ||
            !voicePaused()) return null
        val confirmed = try {
            journal.replace(paused, change.expected)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false // A thrown store can have committed. Never repeat the write.
        }
        pending = change
        if (!confirmed) return null
        return reconcile()
    }

    /** A lost write reply can leave the selector one speaker behind. Never repeat reveal or replace. */
    fun reconcile(): ConnectedReturn? {
        val change = pending ?: return null
        pending = null // Both lookups can synchronously call back, even on a same-speaker transition.
        val writer = publish(change) { voicePaused() }
        if (writer == null) pending = change
        return writer
    }

    /** The audio supervisor certifies the dead writer and silent output at this exact pause. */
    data class Fence(
        val paused: Receipt, val call: CallOccurrence, val audio: CallAudio, val path: VoicePath, val grant: VoiceOwner,
    )

    /** Retain once in the director when revealing, independently of the journal, writer and saves. */
    class Reveal(
        private val paused: Receipt, private val from: ConnectedSelection, private val next: ConnectedSelection,
        private val grant: VoiceOwner,
    ) {
        private var taken = false

        fun resume(writer: ConnectedReturn, fence: Fence?): ConnectedReturn? {
            val state = paused.frame.state as? Connected ?: return null
            if (taken || writer.original !== from || paused.key != from.key || paused.status != Status.Paused ||
                paused.revision !in 2 until Long.MAX_VALUE - 2 || paused.frame.activeMs !in 0..state.elapsedMs ||
                from.key.occurrence <= 0 || from.key.directReply || from.key.onTimeout != null ||
                !writer.matchesLine(paused.frame) || grant.kind != VoiceOwner.Kind.CALL) return null
            if (fence == null || fence.paused != paused || fence.call !== from.call ||
                fence.audio !== writer.audio || fence.grant !== grant) return null
            val change = writer.change(paused, next) ?: return null
            taken = true // Even another writer cannot publish this reveal during a lookup.
            val resumed = writer.publish(change) {
                fence.path.current.value === grant && writer.audio.canListen(from.call) &&
                    writer.audio.holdsVoice(from.call, grant)
            }
            if (resumed == null) taken = false
            return resumed
        }
    }

    private fun publish(change: Change, confirmed: () -> Boolean): ConnectedReturn? {
        val (before, next, expected) = change
        if (current() !== next || journal.selected() != expected || current() !== next ||
            journal.selected() != expected || !confirmed() || selector.call != before ||
            !selector.matches(key.open)) return null
        selector.accept(Position(key.open.id, before.elapsedMs, next.line?.caption?.speaker))
        return ConnectedReturn(selector, journal, audio, next, current)
    }

    private fun selected(frame: Save): Boolean {
        if (current() !== original) return false
        val receipt = journal.selected() ?: return false
        return current() === original && receipt == active && receipt.frame == frame &&
            selector.call == frame.state && selector.matches(key.open)
    }

    // A final read can move the selected speaker without changing this receipt or its held grant.
    private fun stillSelected(claim: Receipt) = journal.selected() == claim && active === claim &&
        selector.call == claim.frame.state && selector.matches(key.open)

    private fun play(frame: Save?): Boolean {
        if (frame == null) {
            val owner = listener ?: return false
            listener = null
            return audio.pause(original.call, owner)
        }
        // Bind every confirmation to this gain. A director lookup may itself advance the journal.
        val claim = active ?: return false
        val owner = audio.listenSelected(original.call, original.bed, line?.voice) {
            selected(frame) && stillSelected(claim)
        } ?: return false
        if (selected(frame) && audio.listening(original.call, owner)) {
            listener = owner
            return true
        }
        audio.pause(original.call, owner)
        return false
    }

    private fun listening(visit: Visit): Receipt? {
        val claim = active ?: return null
        if (!visit.matches(host, key) || !selected(host.save ?: return null) ||
            !visit.matches(host, key) || current() !== original || !stillSelected(claim) ||
            !audio.listening(original.call, listener ?: return null)) return null
        return claim
    }

    /** Refresh only on this writer's own accepted ticks. Delayed starts and stops retain their original receipt. */
    fun speechReceipt(visit: Visit, grant: VoiceOwner): Receipt? {
        if (line?.voice == null) return null
        return listening(visit)?.takeIf { audio.holdsVoice(original.call, grant) }
    }

    fun screen(visit: Visit): ConnectedCall? {
        if (listening(visit) == null) return null
        return selector.connected(key.open, listOfNotNull(line?.caption))
    }
}
