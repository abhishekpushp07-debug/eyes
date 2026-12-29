package studio.apps.calls

import studio.apps.calls.screen.*
import studio.engine.session.CallFact.Open
import studio.engine.session.CallFact.Position
import studio.engine.session.CallSelector
import studio.engine.session.CallState
import studio.engine.session.CallState.*

/** One serial writer. Audio replaces the current mix synchronously, without throwing or reentry. */
internal class RealInterruptions(
    private val selected: CallSelector,
    private val audio: (Save?) -> Boolean,
    submit: (String, Input) -> Unit,
) {
    data class Save(val open: Open, val state: CallState, val lineId: String?, val activeMs: Long)
    class Grant(val ring: IncomingCall.Grant?)

    private var current: Grant? = null
    private var owner: Focus? = null
    private var uncertain = false
    private val issued = mutableSetOf<Pair<String, Boolean>>()
    private val incoming = IncomingCall { id, input ->
        current?.let(::withdraw)
        if (!uncertain) submit(id, input)
    }
    var save: Save? = null
        private set
    val paused get() = owner?.playing != true

    /** Called by the director once per ring or connected segment, never by a restoring view. */
    fun authorize(open: Open, offer: Offer? = null, lineId: String? = null): Grant? {
        val state = selected.call
        if (uncertain || current != null || !selected.matches(open)) return null
        if (state !is Ringing && state !is Dialing && state !is Connected) return null
        if ((state is Ringing) != (offer != null) || (state !is Connected && lineId != null)) return null
        val segment = open.id to (state is Connected)
        if (segment in issued) return null
        val ring = if (offer == null) null else incoming.authorize(open, offer) ?: return null
        issued.add(segment)
        save = Save(open, state, lineId, 0)
        return Grant(ring).also { current = it }
    }

    fun withdraw(grant: Grant) {
        if (current !== grant) return
        current = null
        save = null
        grant.ring?.let(incoming::withdraw)
        owner?.loss()
    }

    private fun live(grant: Grant): Boolean {
        if (current !== grant) return false
        val saved = save ?: return false
        if (selected.call == saved.state && selected.matches(saved.open)) return true
        withdraw(grant)
        return false
    }

    // Equal restored openings cannot establish who owns an action or its time budget.
    fun owns(focus: Focus): Boolean = owner === focus

    fun owns(grant: Grant, focus: Focus): Boolean = current === grant && owns(focus)

    fun request(grant: Grant?, restored: Save): Focus? {
        if (grant == null || owner != null || !live(grant) || restored != save) return null
        return Focus(grant).also { owner = it }
    }

    /** The director advances to a newly revealed line on the same connected grant. */
    fun reveal(grant: Grant, previous: Save, lineId: String, speaker: String?): Boolean {
        if (!live(grant) || previous != save || previous.state !is Connected || paused) return false
        if (lineId.isBlank() || previous.lineId == lineId) return false
        owner?.loss()
        if (uncertain) return false
        selected.accept(Position(previous.open.id, previous.state.elapsedMs, speaker))
        save = previous.copy(state = selected.call, lineId = lineId)
        return true
    }

    /** A loss consumes the listener. A fresh request is needed even when the caller is unchanged. */
    inner class Focus(private val grant: Grant) {
        private var window: IncomingCall.Window? = null
        private var reply: Reply? = null
        var playing = false
            private set

        fun gain() {
            if (owner !== this || !live(grant) || playing) return
            val frame = save ?: return
            grant.ring?.let {
                window = incoming.attach(it, selected, frame.activeMs) ?: return withdraw(grant)
            }
            playing = audio(frame)
            if (!playing) loss()
        }

        fun loss() {
            if (owner !== this) return
            owner = null
            val silence = playing
            playing = false
            reply = null
            save?.let { window?.detach(it.activeMs) }
            window = null
            if (silence && !audio(null)) {
                uncertain = true
                withdraw(grant)
            }
        }

        private fun step(ms: Long): Long? {
            if (!playing || owner !== this || !live(grant) || ms < 0) return null
            val frame = save ?: return null
            val state = frame.state
            val previous = if (state is Connected) state.elapsedMs else frame.activeMs
            if (ms > Long.MAX_VALUE - previous) {
                loss()
                return null
            }
            if (state is Connected) selected.accept(Position(frame.open.id, previous + ms, state.speaking))
            val now = frame.activeMs + ms
            save = frame.copy(state = selected.call, activeMs = now)
            return now
        }

        /** Active deltas only. Message opens the sheet without choosing the option. */
        fun advance(ms: Long, press: Control? = null): Reply? {
            val now = step(ms) ?: return null
            val ring = window ?: return null
            when (press) {
                null -> ring.sample(now)
                Control.Message -> {
                    val sheet = ring.openReply(now) ?: return null
                    return Reply(sheet).also { reply = it }
                }
                else -> ring.press(press, now)
            }
            return null
        }

        inner class Reply(private val sheet: IncomingCall.Window.Reply) {
            val option get() = sheet.option

            fun cancel() {
                if (reply !== this) return
                reply = null
                sheet.cancel()
            }

            fun confirm(ms: Long) {
                if (reply !== this) return
                step(ms)?.let(sheet::confirm)
            }
        }
    }
}
