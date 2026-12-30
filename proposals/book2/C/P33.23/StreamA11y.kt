package studio.apps.stream

import java.util.concurrent.CancellationException
import studio.script.model.ir.StreamEffect

/** One retained visit, one serial owner. Feed committed events in order even when the stage is hidden. */
internal class StreamA11y(
    private val live: String,
    private val pass: String,
    private val effectWords: (StreamEffect) -> String,
    private val endsAt: (String) -> String,
    private val lastMinute: String,
    private val fuseLength: (Long) -> String,
    private val polite: (String) -> Unit,
) {
    /** Retain one queue across controller changes. Report each request's actual end and drain on the serial writer. */
    class PoliteQueue private constructor(private val output: Output) : (String) -> Unit {
        constructor() : this(Output())

        private class Output {
            lateinit var current: PoliteQueue
            var active: Ticket? = null
            var sending = false
        }

        init { output.current = this }

        internal class Notice(private var result: ((Boolean) -> Unit)?) {
            fun settle(completed: Boolean) {
                val callback = result ?: return
                result = null
                callback(completed)
            }
        }

        private val pending = ArrayDeque<Pair<String, Notice?>>()
        private var selected: Surface? = null
        private var warning: Notice? = null
        private var revokeOffer: (() -> Unit)? = null

        private fun select(next: Notice?) {
            val old = warning
            val revoke = revokeOffer
            warning = next
            revokeOffer = null
            // Publish the replacement first. Either callback may rebind inline.
            if (revoke != null) revoke()
            else if (old != null && old !== output.active?.id) {
                pending.removeAll { it.second === old }
                old.settle(false)
            }
        }

        /** Drop unissued speech at a visit boundary, retaining the actual in-flight request until silence. */
        fun nextVisit(): PoliteQueue? {
            if (output.current !== this) return null
            selected = null
            pending.clear()
            return PoliteQueue(output).also { select(null) }
        }

        inner class Surface internal constructor(internal val start: (String, Ticket) -> Boolean) {
            fun pause() {
                if (selected !== this) return
                selected = null
                select(null)
            }

            /** Bind this one-use check to a fresh Continue action. A cut never counts as a reading. */
            fun warning(words: String): () -> Boolean = warning(words) {}

            /** Settle the exact consumed reading once, after any issued output ends and drains. */
            fun warning(words: String, settle: (Boolean) -> Unit) = warning(words, {}, settle)

            /** Cancel the exact presenter if an offered Continue is withdrawn before its press. */
            fun warning(words: String, revoke: () -> Unit, settle: (Boolean) -> Unit): () -> Boolean {
                if (selected !== this) {
                    settle(false)
                    return { false }
                }
                val id = Notice { completed ->
                    if (completed) revokeOffer = revoke
                    settle(completed)
                }
                pending.addLast(words to id)
                select(id)
                dispatch()
                return {
                    if (selected !== this || warning !== id || revokeOffer == null) false else {
                        revokeOffer = null
                        warning = null
                        true
                    }
                }
            }
        }

        inner class Ticket internal constructor(val surface: Surface, internal val id: Notice?) {
            private var success: Boolean? = null
            private var silent = false
            private var startSettled = false

            internal fun settleStart() {
                startSettled = true
                finish()
            }

            fun terminal() = end(false)
            fun finished() = end(true)

            private fun end(ok: Boolean) {
                if (success != null) return
                success = ok
                finish()
            }

            fun drained() {
                silent = true
                finish()
            }

            private fun finish() {
                if (!startSettled || success == null || !silent || output.active !== this) return
                val completed = success == true && id != null && warning === id && selected === surface
                output.active = null
                if (!completed && warning === id) warning = null
                id?.settle(completed)
                dispatch()
            }
        }

        fun attach(send: (String, Ticket) -> Unit) = attachChecked { words, ticket ->
            send(words, ticket)
            true
        }

        /** Return false only for a definitive refusal with no output to drain. */
        fun attachChecked(start: (String, Ticket) -> Boolean) = Surface(start).also {
            if (output.current !== this) return@also
            selected = it
            select(null)
            dispatch()
        }

        override fun invoke(words: String) {
            if (output.current !== this) return
            pending.addLast(words to null)
            dispatch()
        }

        private fun dispatch() {
            if (output.sending) return
            output.sending = true
            var cancellation: Exception? = null
            try {
                // Inline callbacks may replace even the visit. Resume the loop on the latest owner.
                while (output.active == null) {
                    val visit = output.current
                    val surface = visit.selected ?: break
                    val (words, id) = visit.pending.removeFirstOrNull() ?: break
                    if (id != null && visit.warning !== id) continue
                    val ticket = visit.Ticket(surface, id)
                    output.active = ticket
                    // Inline completion cannot enable Continue before the start result and any replacement.
                    val accepted = try {
                        surface.start(words, ticket)
                    } catch (failure: Exception) {
                        // Output may already be queued. Revoke this reader before settling even inline callbacks.
                        surface.pause()
                        ticket.settleStart()
                        // A replacement queued inline cannot dispatch until this loop runs again.
                        if (failure is CancellationException || failure is InterruptedException) {
                            if (cancellation == null) cancellation = failure
                        }
                        continue
                    }
                    if (accepted) {
                        ticket.settleStart()
                    } else {
                        output.active = null
                        if (id != null) {
                            if (visit.warning === id) visit.warning = null
                            id.settle(false)
                        } else if (output.current === visit) {
                            // Keep an unspoken caption for the next surface without spinning on a refusal.
                            visit.pending.addFirst(words to null)
                            surface.pause()
                        }
                    }
                }
            } finally {
                output.sending = false
            }
            cancellation?.let { throw it }
        }
    }

    class Button(val name: String, val state: String? = null, val activate: () -> Boolean)

    /** Both ages are foreground milliseconds since presentation, independent of the time allowance. */
    data class Press(val reader: Boolean, val ageMs: Long, val downAgeMs: Long = ageMs) {
        val allowed get() = downAgeMs in (if (reader) 1_200L else 600L)..ageMs
    }

    private var selected: Host? = null
    private var caption = -1L
    private var effect = -1L
    private var span = -1L
    private var warned = -1L
    private var prompt = -1L
    private var resolved = false
    private var submitting = false
    private var retired = false

    fun attach() = Host().also { if (!retired) selected = it }

    /** Keep committed announcements and the decision across controller changes, never buttons or gestures. */
    fun replace(polite: (String) -> Unit): StreamA11y? {
        if (retired || submitting) return null
        val next = StreamA11y(live, pass, effectWords, endsAt, lastMinute, fuseLength, polite)
        next.caption = caption
        next.effect = effect
        next.span = span
        next.warned = warned
        next.prompt = prompt
        next.resolved = resolved
        retired = true
        selected = null
        return next
    }

    inner class Host internal constructor() {
        private var window: Button? = null
        private var rows: List<Button> = emptyList()

        fun pause() {
            if (selected === this) selected = null
        }

        // Each revealed beat has its own ordinal across openings. Identical words can occur twice.
        fun caption(ordinal: Long, words: String) {
            if (selected !== this || ordinal <= caption) return
            caption = ordinal
            polite(words)
        }

        fun effect(ordinal: Long, cue: StreamEffect) {
            if (selected !== this || ordinal <= effect) return
            val words = effectWords(cue)
            if (selected !== this || ordinal <= effect) return
            effect = ordinal
            polite(words)
        }

        /** Use the director's story minute boundary. The current total can contain several rates. */
        fun span(visit: Long, end: String, inLastMinute: Boolean) {
            if (selected !== this || visit < span || visit < 0) return
            if (visit > span) {
                val words = endsAt(end)
                if (selected !== this || visit < span) return
                if (visit > span) {
                    span = visit
                    polite(words)
                }
            }
            if (selected === this && span == visit && inLastMinute && warned < visit) {
                warned = visit
                polite(lastMinute)
            }
        }

        /** Merge the live mark and newest beat. Only the retained polite channel posts speech. */
        fun window(newest: String?, open: (() -> Boolean)?): Button? {
            if (selected !== this) return null
            window = null
            if (open == null) return null
            lateinit var button: Button
            button = Button(live, newest) { selected === this && window === button && open() }
            window = button
            return button
        }

        fun dismiss() {
            // A dismissal invalidates even a first bind still sampling its prompt.
            rows = ArrayList(0)
        }

        private fun canBind(occurrence: Long) = selected === this && occurrence >= 0 &&
            (occurrence > prompt || occurrence == prompt && !resolved)

        /** Verify the prompt before speaking. Read it again at the instant of activation. */
        fun fuseAt(
            occurrence: Long, durationMs: Long, options: List<String>, reader: Boolean,
            nowMs: () -> Long, ageAt: (Long) -> Long?, submit: (Long, Int?) -> Boolean,
        ) = fuseAt(occurrence, durationMs, options, reader, nowMs, ageAt, pass, submit)

        fun fuseAt(
            occurrence: Long,
            durationMs: Long,
            options: List<String>,
            reader: Boolean,
            nowMs: () -> Long,
            ageAt: (Long) -> Long?,
            passLabel: String,
            submit: (Long, Int?) -> Boolean,
        ): List<Button> {
            if (!canBind(occurrence)) return emptyList()
            val previous = rows
            if (ageAt(nowMs()) == null || rows !== previous) return emptyList()
            var at = 0L
            return fuse(occurrence, durationMs, options, {
                at = nowMs()
                ageAt(at)?.let { Press(reader, it) }
            }, passLabel) { submit(at, it) }
        }

        fun fuse(
            occurrence: Long, durationMs: Long, options: List<String>, sample: () -> Press?, submit: (Int?) -> Boolean,
        ) = fuse(occurrence, durationMs, options, sample, pass, submit)

        /** A timed sheet has no pass row. Its semantics still need a distinct confirmation target. */
        fun <T : Any> fuseFaces(
            occurrence: Long,
            durationMs: Long,
            options: List<T>,
            passFace: T,
            label: (T) -> String,
            sample: () -> Press?,
            submit: (T) -> Boolean,
        ): List<Button> {
            if (!canBind(occurrence)) return emptyList()
            val previous = rows
            val choices = options.toList()
            if (rows !== previous || !canBind(occurrence)) return emptyList()
            val repeated = choices.indices.any { i ->
                choices[i] === passFace || (0 until i).any { j -> choices[i] === choices[j] }
            }
            if (repeated) {
                dismiss()
                return emptyList()
            }
            val names = choices.map(label)
            val passName = label(passFace)
            if (rows !== previous) return emptyList()
            return fuse(occurrence, durationMs, names, sample, passName) { index ->
                submit(if (index == null) passFace else choices[index])
            }
        }

        /** Bind the displayed pass face separately. Its selection always requests deliberate expiry. */
        fun fuse(
            occurrence: Long,
            durationMs: Long,
            options: List<String>,
            sample: () -> Press?,
            passLabel: String,
            submit: (Int?) -> Boolean,
        ): List<Button> {
            if (!canBind(occurrence)) return emptyList()
            // Reading borrowed labels can synchronously bind a newer sheet or cancel this one.
            val previous = rows
            val labels = options + passLabel
            if (rows !== previous || !canBind(occurrence)) return emptyList()
            // A surface may withdraw while the lexicon prepares speech. Commit only at delivery.
            val length = if (occurrence > prompt) fuseLength(durationMs) else null
            if (rows !== previous || !canBind(occurrence)) return emptyList()
            if (length != null) {
                prompt = occurrence
                resolved = false
            }
            val buttons = labels.mapIndexed { index, label ->
                val option = index.takeUnless { it == labels.lastIndex }
                lateinit var button: Button
                button = Button(label) {
                    if (submitting || resolved || selected !== this || button !in rows) return@Button false
                    submitting = true
                    try {
                        val press = sample()
                        if (press?.allowed != true || selected !== this || button !in rows) return@Button false
                        val accepted = submit(option)
                        if (accepted && prompt == occurrence) {
                            resolved = true
                            dismiss()
                        }
                        accepted
                    } finally {
                        submitting = false
                    }
                }
                button
            }
            // A polite callback can synchronously replace this binding or close the sheet.
            rows = buttons
            if (length != null) polite(length)
            return if (selected === this && rows === buttons) buttons else emptyList()
        }
    }
}
