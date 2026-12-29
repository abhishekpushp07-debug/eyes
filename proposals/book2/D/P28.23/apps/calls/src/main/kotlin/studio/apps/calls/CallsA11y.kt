package studio.apps.calls

import studio.apps.calls.screen.*
import studio.engine.session.CallFact.LengthOnly
import studio.engine.session.CallState.Connected
import studio.engine.session.CallState.Ringing

/** Retain on the serial writer, outside both restorable views. Only finished, revealed lines enter here. */
internal class CallsA11y(private val host: RealInterruptions, private val announce: (Announcement) -> Unit) {
    companion object {
        const val PULSE_HZ = 1
    }

    sealed interface Announcement
    data class Incoming(val caller: String, val actions: List<Control>) : Announcement
    data class PoliteLine(val speaker: String?, val words: String) : Announcement
    data class Duration(val time: String, val note: String?) : Announcement

    data class Ring(val sound: Boolean, val ringHaptic: Boolean, val reduceMotion: Boolean) {
        val fullScreen = true
        val pulseHz = if (reduceMotion) 0 else PULSE_HZ
    }

    private val arrivals = mutableSetOf<String>()
    private val lines = mutableSetOf<Pair<String, String>>()
    private val durations = mutableSetOf<String>()
    private var sheet: CallReplies.Visit.Sheet? = null

    /** P28.06 via the active P28.21 visit. Message offers require the P28.10 sheet. */
    fun incoming(caller: String, grant: RealInterruptions.Grant, focus: RealInterruptions.Focus): Node? {
        if (!host.owns(grant, focus)) return null
        val ring = grant.ring ?: return null
        if (ring.ring != host.save?.open || (ring.offer as? Offer.Choice)?.message != null) return null
        return node(caller, ring.offer, { active(focus) }) { ms, control ->
            focus.advance(ms, control)
            null
        }
    }

    /** The writer supplies the same resolved choice it passed to CallReplies.authorize. */
    fun incoming(caller: String, choice: Offer.Choice, visit: CallReplies.Visit): Node? {
        if (choice.message == null || !visit.matches(host, choice)) return null
        return node(caller, choice, { visit.sample(0) != null }, visit::press)
    }

    private fun node(
        caller: String,
        offer: Offer,
        live: () -> Boolean,
        press: (Long, Control) -> CallReplies.Visit.Sheet?,
    ): Node? {
        if (caller.isBlank() || !live()) return null
        val saved = host.save ?: return null
        if (saved.state !is Ringing || saved.open.staged != (offer is Offer.Choice)) return null
        val actions = when (offer) {
            is Offer.Performed -> listOf(Control.Answer)
            is Offer.Choice -> listOfNotNull(
                offer.answer?.let { Control.Answer },
                offer.decline?.let { Control.Decline },
                offer.message?.let { Control.Message },
            )
        }
        val arrival = Incoming(caller, actions)
        if (arrivals.add(saved.open.id)) announce(arrival)
        return Node(arrival, offer.durationMs, live, press)
    }

    inner class Node(
        val description: Incoming,
        private val waitMs: Long,
        private val live: () -> Boolean,
        private val press: (Long, Control) -> CallReplies.Visit.Sheet?,
    ) {
        val actions get() = if (live() && sheet?.text == null) description.actions else emptyList()

        fun ring(sound: Boolean, ringHaptic: Boolean, reduceMotion: Boolean): Ring? =
            if (live()) Ring(sound, ringHaptic, reduceMotion) else null

        /** Supply the active time delta once. Only Message opens a sheet and requires a second action. */
        fun perform(control: Control, ms: Long): CallReplies.Visit.Sheet? {
            if (ms < 0 || control !in actions) return null
            return press(ms, control).also { sheet = it }
        }

        /** Reader query only. Count the current cycle until its final millisecond. */
        fun ringsLeft(): Int? {
            if (!live()) return null
            val elapsed = host.save?.activeMs ?: return null
            return ((waitMs - elapsed + Offer.CYCLE_MS - 1) / Offer.CYCLE_MS).toInt()
        }
    }

    private fun active(focus: RealInterruptions.Focus): Boolean {
        if (!host.owns(focus)) return false
        focus.advance(0)
        return focus.playing
    }

    private fun connected(focus: RealInterruptions.Focus) = active(focus) && host.save?.state is Connected

    fun caption(focus: RealInterruptions.Focus, lineId: String, row: Caption) {
        if (!connected(focus) || lineId.isBlank()) return
        val saved = host.save ?: return
        val state = saved.state as? Connected ?: return
        if (saved.open.id != row.occurrence || saved.lineId != lineId || state.speaking != row.speaker) return
        if (lines.add(row.occurrence to lineId)) announce(PoliteLine(row.speaker, row.words))
    }

    fun endAction(focus: RealInterruptions.Focus, end: EndControl.Window): (() -> Unit)? {
        if (!connected(focus) || !end.enabled) return null
        return { if (connected(focus)) end.end() }
    }

    /** Invoke from the lapse reveal callback only. No frame or running timer is a live region. */
    fun ended(event: LengthOnly) {
        if (!durations.add(event.id)) return
        val final = event.ended("")
        announce(Duration(final.time, final.narration?.text))
    }
}
