package studio.apps.calls

import studio.apps.calls.screen.*
import studio.apps.calls.screen.CallReplies.Line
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

    data class Key(
        val occurrence: Long, val open: Open, val offer: Offer?, val onTimeout: Int? = null,
        val directReply: Boolean = false,
    )
    enum class Status { Paused, Active, Spent }
    data class Receipt(val key: Key, val frame: Save, val revision: Long = 0, val status: Status = Status.Paused)

    /** Selected independently of both saves. Replace must compare the entire previous record atomically. */
    interface Journal {
        fun selected(): Receipt?
        fun replace(previous: Receipt, next: Receipt): Boolean
    }

    /** Immutable P28.10 binding and current direct lookup, independent of the two screen saves. */
    interface ReplyJournal : Journal {
        fun original(key: Key, option: Int): Line?
        fun resolve(key: Key, option: Int): Line?
    }

    /** Independent of both saves. Certify only after fencing the dead owner and its audio. */
    interface DeathJournal : Journal {
        fun confirmedStopped(): Receipt?
    }

    fun recoverAfterDeath(key: Key?, restored: Save, journal: DeathJournal, clock: () -> Long): Visit? {
        val stopped = journal.confirmedStopped() ?: return null
        if (stopped.status != Status.Active || stopped.revision <= 0) return null
        return prepare(key, restored, journal, clock, stopped)
    }

    /** Recover only a quiescent segment. The authority, never a projection, confirms prior silence. */
    fun recover(key: Key?, restored: Save, journal: Journal, clock: () -> Long): Visit? =
        prepare(key, restored, journal, clock, null)

    private fun prepare(
        key: Key?,
        restored: Save,
        journal: Journal,
        clock: () -> Long,
        stopped: Receipt?,
    ): Visit? {
        val record = journal.selected() ?: return null
        if (key == null || key.occurrence <= 0 || record.key != key || key.open != restored.open) return null
        if (record.revision !in 0 until Long.MAX_VALUE - 1) return null
        if (stopped == null) {
            if (record.status != Status.Paused) return null
        } else if (record != stopped) return null
        if (record.frame != restored || restored.state != selected.call || restored.activeMs < 0) return null
        if (restored.lineId?.isBlank() == true || current != null || recovery != null) return null
        val offer = key.offer
        if (key.directReply && (offer as? Offer.Choice)?.message == null) return null
        if (offer is Offer.Choice) {
            val timeout = key.onTimeout ?: return null
            val options = listOfNotNull(offer.answer, offer.decline, offer.message) + timeout.toString()
            if (options.toSet() != options.indices.map { it.toString() }.toSet()) return null
        } else if (key.onTimeout != null) return null
        if (offer != null && restored.activeMs >= offer.durationMs) return null
        val connected = restored.state as? Connected
        if (connected != null && restored.activeMs > connected.elapsedMs) return null
        val grant = authorize(key.open, offer, restored.lineId) ?: return null
        // Replay only the elapsed prefix, never a terminal sample or a sheet.
        grant.ring?.let {
            val replay = incoming.attach(it, selected, 0) ?: return null
            replay.detach(restored.activeMs)
        }
        save = restored
        val focus = request(grant, restored) ?: return null
        return Visit(record, journal, clock, focus).also { recovery = it }
    }

    private var recovery: Visit? = null

    /** One focus interval per fresh writer. Clock is monotonic milliseconds, sampled once per event. */
    inner class Visit internal constructor(
        private var record: Receipt,
        private val journal: Journal,
        private val clock: () -> Long,
        private val focus: Focus,
    ) {
        private var last = 0L
        private var sheet: Focus.Reply? = null
        private var direct: Line? = null

        // The UI can compare sheet identity without receiving a clock-bypassing Reply.
        val reply: Any? get() = sheet?.identity?.takeIf { focus.playing }

        fun matches(owner: RealInterruptions, key: Key): Boolean =
            owner === this@RealInterruptions && recovery === this && record.key == key &&
                record.status == Status.Active && owns(focus) && focus.playing &&
                save == record.frame && selected.call == record.frame.state &&
                selected.matches(key.open) && journal.selected() == record

        private fun resolved(): Line? {
            val source = journal as? ReplyJournal ?: return null
            val key = record.key
            val index = (key.offer as? Offer.Choice)?.message?.toIntOrNull() ?: return null
            val line = source.original(key, index) ?: return null
            if (line.occurrence != key.occurrence || line.ringId != key.open.id || line.option != index) return null
            if (line.contact != key.open.contact || line.thread.isBlank() || line.text.isBlank()) return null
            return line.takeIf {
                source.resolve(key, index) == it && selected.matches(key.open) &&
                    selected.call == record.frame.state && journal.selected() == record
            }
        }

        internal fun spend(frame: Save, input: Input): Boolean {
            if (!write(Status.Spent, frame)) return false
            val key = record.key
            if (!key.directReply || input !is Input.Choose || input.option != (key.offer as? Offer.Choice)?.message) {
                return true
            }
            // A changed mapping during silence or commit cannot release a message or unlock a retry.
            return direct != null && direct == resolved()
        }

        private fun write(status: Status, frame: Save = record.frame): Boolean {
            if (record.revision == Long.MAX_VALUE || record.status == Status.Spent) return false
            val next = record.copy(frame = frame, revision = record.revision + 1, status = status)
            // The write may have succeeded just before a different occurrence took its place.
            if (!journal.replace(record, next) || journal.selected() != next) return false
            record = next
            return true
        }

        fun gain(): Boolean {
            // A certified dead owner stays Active until this exact revision is atomically replaced.
            if (!owns(focus) || focus.playing || record.status == Status.Spent) return false
            last = clock()
            if (last < 0 || !write(Status.Active)) {
                focus.loss()
                return false
            }
            focus.gain()
            if (focus.playing && !matches(this@RealInterruptions, record.key)) {
                focus.loss()
                return false
            }
            if (!focus.playing && !uncertain && save != null) write(Status.Paused)
            return focus.playing
        }

        private fun delta(): Long? {
            if (!focus.playing || !owns(focus)) return null
            val now = clock()
            if (now < last || journal.selected() != record) {
                focus.loss()
                return null
            }
            val elapsed = now - last
            last = now
            return elapsed
        }

        fun sample(press: Control? = null): String? =
            advance(press.takeUnless { it == Control.Message && record.key.directReply })

        private fun advance(press: Control?): String? {
            val opened = focus.advance(delta() ?: return null, press)
            val frame = save ?: return null
            if (!focus.playing) return null
            if (frame != record.frame && !write(Status.Active, frame)) {
                focus.loss()
                return null
            }
            if (opened != null) sheet = opened
            return opened?.option
        }

        /** Reopen on the current timer. No saved sheet, option or label can stand in for a fresh gesture. */
        fun openReply(): DirectSheet? {
            if (!record.key.directReply || reply != null || !matches(this@RealInterruptions, record.key)) return null
            val line = resolved() ?: return null
            advance(Control.Message) ?: return null
            direct = line
            return DirectSheet(sheet ?: return null)
        }

        inner class DirectSheet internal constructor(private val token: Focus.Reply) {
            private fun live() = sheet === token && matches(this@RealInterruptions, record.key)
            val text get() = direct?.takeIf { live() && it == resolved() }?.text

            fun cancel() {
                if (live()) dismiss()
            }

            fun choose() {
                if (text != null) sheet?.confirm(delta() ?: return)
            }
        }

        /** Call only for the director's current performed end. True permits one submission. */
        fun finishConnected(host: RealInterruptions, key: Key): Boolean =
            closeConnected(host, key, Status.Spent) != null

        /** Only this acknowledged, silent checkpoint may be compared when moving to another line. */
        fun pauseConnected(host: RealInterruptions, key: Key): Receipt? =
            closeConnected(host, key, Status.Paused)

        private fun closeConnected(host: RealInterruptions, key: Key, status: Status): Receipt? {
            if (record.frame.state !is Connected || !matches(host, key)) return null
            focus.advance(delta() ?: return null)
            if (!focus.playing) return null
            focus.loss()
            val finalFrame = save ?: return null
            if (uncertain || !write(status, finalFrame)) return null
            return record
        }

        fun cancel() {
            if (!record.key.directReply) dismiss()
        }

        private fun dismiss() {
            val pending = sheet ?: return
            sample() // A timeout on the dismissal tick still wins.
            sheet = null
            direct = null
            pending.cancel()
        }

        fun confirm() {
            if (!record.key.directReply) sheet?.confirm(delta() ?: return)
        }

        fun loss() {
            if (!focus.playing) return focus.loss()
            sample()
            if (!focus.playing) return
            focus.loss()
            if (!uncertain) save?.let { write(Status.Paused, it) }
        }
    }

    private var current: Grant? = null
    private var owner: Focus? = null
    private var uncertain = false
    private val issued = mutableSetOf<Pair<String, Boolean>>()
    private val incoming = IncomingCall { id, input ->
        val grant = current ?: return@IncomingCall
        val finalFrame = save ?: return@IncomingCall
        withdraw(grant) // Clears save and requests silence before committing the terminal sample.
        if (uncertain || recovery?.spend(finalFrame, input) == false) return@IncomingCall
        // Silence and the terminal write may outlast the selected opening, even for the same caller.
        if (selected.ringingId == id) submit(id, input)
    }
    var save: Save? = null
        private set
    val paused get() = owner?.playing != true

    /** Called by the director once per ring or connected segment, never by a restoring view. */
    fun authorize(open: Open, offer: Offer? = null, lineId: String? = null): Grant? {
        val state = selected.call
        if (uncertain || recovery != null || current != null || !selected.matches(open)) return null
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
    fun owns(selector: CallSelector): Boolean = selected === selector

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
            // Match CallTiming's finite budget before adding a delayed callback to a restored prefix.
            val elapsed = grant.ring?.let { minOf(ms, it.offer.durationMs - frame.activeMs) } ?: ms
            if (elapsed > Long.MAX_VALUE - previous) {
                loss()
                return null
            }
            if (state is Connected) selected.accept(Position(frame.open.id, previous + elapsed, state.speaking))
            val now = frame.activeMs + elapsed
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
            val identity = Any()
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
