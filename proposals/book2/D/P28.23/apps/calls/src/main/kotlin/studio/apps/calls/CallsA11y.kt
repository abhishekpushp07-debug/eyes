package studio.apps.calls

import studio.apps.calls.screen.*
import studio.engine.session.CallFact.LengthOnly
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Connected
import studio.engine.session.CallState.Ringing
import kotlin.math.abs

/** Retain on the serial writer, outside both restorable views. Only finished, revealed lines enter here. */
internal class CallsA11y(
    private val host: RealInterruptions,
    private val ends: EndControl,
    private val announce: (Announcement) -> Unit,
) {
    companion object {
        const val PULSE_HZ = 1
    }

    sealed interface Announcement
    data class Incoming(val caller: String, val actions: List<Control>) : Announcement
    data class PoliteLine(val speaker: String?, val words: String) : Announcement
    data class Duration(val time: String, val note: String?) : Announcement

    data class Ring(val sound: Boolean, val ringHaptic: Boolean, val reduceMotion: Boolean, val activeMs: Long) {
        val fullScreen = true
        val pulseHz = if (reduceMotion) 0 else PULSE_HZ
        // Modulate only the highlight. The full-screen caller and controls never fade out.
        private val halfMs = 500L / PULSE_HZ
        val highlight = if (reduceMotion) 1f else abs(activeMs % (2 * halfMs) - halfMs) / halfMs.toFloat()
    }

    private val arrivals = mutableSetOf<String>()
    private val lines = mutableSetOf<Pair<String, String>>()
    private val durations = mutableSetOf<String>()
    private var sheet: CallReplies.Visit.Sheet? = null
    private var attachedEnd: EndControl.Window? = null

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
        val arrival = description(caller, offer)
        if (arrivals.add(saved.open.id)) announce(arrival)
        return Node(arrival, offer.durationMs, live, press)
    }

    private fun description(caller: String, offer: Offer) = Incoming(caller, when (offer) {
        is Offer.Performed -> listOf(Control.Answer)
        is Offer.Choice -> listOfNotNull(
            offer.answer?.let { Control.Answer },
            offer.decline?.let { Control.Decline },
            offer.message?.let { Control.Message },
        )
    })

    private var replySource: RealInterruptions.ReplyJournal? = null

    /** Bind the lookup only when this exact journal creates the host's one recovery visit. */
    fun recoverReply(
        key: RealInterruptions.Key,
        saved: RealInterruptions.Save,
        journal: RealInterruptions.ReplyJournal,
        clock: () -> Long,
        afterDeath: Boolean = false,
    ): RealInterruptions.Visit? {
        if (!key.directReply) return null
        val visit = if (afterDeath) {
            host.recoverAfterDeath(key, saved, journal as? RealInterruptions.DeathJournal ?: return null, clock)
        } else host.recover(key, saved, journal, clock)
        if (visit != null) replySource = journal
        return visit
    }

    /** Same P28.10 checks as Visit.openReply, without spending a gesture or sampling the clock. */
    private fun available(key: RealInterruptions.Key): Boolean {
        val option = (key.offer as? Offer.Choice)?.message ?: return true
        val source = replySource ?: return false
        val index = option.toIntOrNull() ?: return false
        val line = source.original(key, index) ?: return false
        return key.directReply && line.occurrence == key.occurrence && line.ringId == key.open.id &&
            line.option == index && line.contact == key.open.contact && line.thread.isNotBlank() &&
            line.text.isNotBlank() && source.resolve(key, index) == line
    }

    fun recovered(
        caller: String,
        key: RealInterruptions.Key,
        visit: RealInterruptions.Visit,
        claimArrival: (Long) -> Boolean?,
    ): RecoveredNode? {
        if (caller.isBlank() || !visit.matches(host, key)) return null
        val offer = key.offer ?: return null
        val node = RecoveredNode(description(caller, offer), offer.durationMs, key, visit)
        if (claimArrival(key.occurrence) ?: return null) {
            val arrival = node.description
            if (!visit.matches(host, key)) return null
            announce(arrival)
        }
        return node
    }

    abstract inner class RingNode(
        private val arrival: Incoming,
        protected val waitMs: Long,
        protected val live: () -> Boolean,
        private val covered: () -> Boolean,
    ) {
        protected open fun availableActions() = arrival.actions
        val actions: List<Control> get() = if (live() && !covered()) availableActions() else emptyList()
        val description get() = arrival.copy(actions = actions)

        fun ring(sound: Boolean, ringHaptic: Boolean, reduceMotion: Boolean): Ring? {
            if (!live()) return null
            return Ring(sound, ringHaptic, reduceMotion, host.save?.activeMs ?: return null)
        }

        /** Reader query only. Count the current cycle until its final millisecond. */
        fun ringsLeft(): Int? {
            if (!live()) return null
            val elapsed = host.save?.activeMs ?: return null
            return ((waitMs - elapsed + Offer.CYCLE_MS - 1) / Offer.CYCLE_MS).toInt()
        }
    }

    inner class Node(
        description: Incoming,
        waitMs: Long,
        live: () -> Boolean,
        private val press: (Long, Control) -> CallReplies.Visit.Sheet?,
    ) : RingNode(description, waitMs, live, { sheet?.text != null }) {
        /** Supply the active time delta once. Only Message opens a sheet and requires a second action. */
        fun perform(control: Control, ms: Long): CallReplies.Visit.Sheet? {
            if (ms < 0 || control !in actions) return null
            return press(ms, control).also { sheet = it }
        }
    }

    /** P28.10 reply semantics on the P28.21 writer. No restored gesture can supply elapsed time. */
    inner class RecoveredNode(
        description: Incoming,
        waitMs: Long,
        private val key: RealInterruptions.Key,
        private val visit: RealInterruptions.Visit,
    ) : RingNode(description, waitMs, { visit.matches(host, key) }, { visit.reply != null }) {
        override fun availableActions(): List<Control> {
            val ready = available(key)
            if (!live()) return emptyList()
            val controls = super.availableActions()
            return if (ready) controls else controls - Control.Message
        }

        fun sample(): Int? {
            if (!live()) return null
            visit.sample()
            if (!live()) return null
            val elapsed = host.save?.activeMs ?: return null
            return 1 + (elapsed * 3 / waitMs).toInt()
        }

        fun perform(control: Control): RealInterruptions.Visit.DirectSheet? {
            if (control !in actions) return null
            if (control == Control.Message) return visit.openReply()
            visit.sample(control)
            return null
        }
    }

    private fun active(focus: RealInterruptions.Focus): Boolean {
        if (!host.owns(focus)) return false
        focus.advance(0)
        return focus.playing
    }

    private fun connected(focus: RealInterruptions.Focus) = active(focus) && host.save?.state is Connected

    fun caption(focus: RealInterruptions.Focus, lineId: String, row: Caption) {
        if (!connected(focus) || lineId.isBlank() || row.words.isBlank()) return
        val saved = host.save ?: return
        val state = saved.state as? Connected ?: return
        if (saved.open.id != row.occurrence || saved.lineId != lineId || state.speaking != row.speaker) return
        if (lines.add(row.occurrence to lineId)) announce(PoliteLine(row.speaker, row.words))
    }

    /** Only the independent writer can resolve the committed words or claim delivery across visits. */
    fun recoveredCaption(
        key: RealInterruptions.Key,
        visit: RealInterruptions.Visit,
        revealed: (RealInterruptions.Key, String) -> Caption?,
        claimLine: (Long, String) -> Boolean?,
    ) {
        if (!visit.matches(host, key)) return
        val saved = host.save ?: return
        val state = saved.state as? Connected ?: return
        val id = saved.lineId ?: return
        val row = revealed(key, id) ?: return
        if (row.occurrence != key.open.id || row.speaker != state.speaking || row.words.isBlank()) return
        if (claimLine(key.occurrence, id) == true) announce(PoliteLine(row.speaker, row.words))
    }

    interface RecoveredEnd {
        val enabled: Boolean
        fun end()
        fun detach()
    }

    /** Keep the raw P28.07 window private so both touch and semantics must spend the same visit. */
    fun recoveredEnd(
        key: RealInterruptions.Key,
        visit: RealInterruptions.Visit,
        selector: CallSelector,
        waiting: (RealInterruptions.Key) -> EndControl.Grant?,
    ): RecoveredEnd? {
        if (!host.owns(selector) || !visit.matches(host, key) || selector.call !is Connected) return null
        val grant = waiting(key) ?: return null
        if (grant.waiting.open != key.open) return null
        val window = ends.attachWriter(grant, selector) ?: return null
        return object : RecoveredEnd {
            override val enabled get() = visit.matches(host, key) && waiting(key) === grant && window.enabled
            override fun detach() = window.detach()
            override fun end() {
                if (enabled && visit.finishConnected(host, key)) window.end()
            }
        }
    }

    /** Share the retained issuer's one window between the touch control and its semantics action. */
    fun attachEnd(
        focus: RealInterruptions.Focus,
        grant: EndControl.Grant?,
        view: CallSelector,
    ): EndControl.Window? {
        if (grant == null || !connected(focus) || grant.waiting.open != host.save?.open) return null
        return ends.attach(grant, view)?.also { attachedEnd = it }
    }

    fun endAction(focus: RealInterruptions.Focus, end: EndControl.Window): (() -> Unit)? {
        if (attachedEnd !== end || !connected(focus) || !end.enabled) return null
        return { if (attachedEnd === end && connected(focus)) end.end() }
    }

    /** Invoke from the lapse reveal callback only. No frame or running timer is a live region. */
    fun ended(event: LengthOnly) {
        if (!durations.add(event.id)) return
        val final = event.ended("")
        announce(Duration(final.time, final.narration?.text))
    }
}
