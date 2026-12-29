package studio.engine.director

// Neutral stand-in for the kernel type. Due offsets are precomputed by the binding.
data class StoryInstant(val epochMinute: Long) {
    @Deprecated("Use epochMinute") val minute get() = Math.toIntExact(epochMinute)
}
data class SpanState(val totalMs: Long, val remainingMs: Long, val endsAt: StoryInstant)

/** Retain one instance per visit. The lifecycle owner supplies monotonic samples for each host. */
class RealtimeRun(
    private val capMs: Long,
    private val endsAt: StoryInstant,
    schedule: List<Cue>,
    initial: Rate = Rate.Standard
) {
    data class Cue(val item: Int, val dueMs: Long)
    // Sixth-millisecond units keep 1x, 2x and 3x changes exact through a return.
    enum class Rate(val units: Long) { Standard(6), DoubleTime(3), Extended(2), Untimed(0) }
    data class Edit(val activeMs: Long, val rate: Rate)
    sealed interface Event { val activeMs: Long }
    data class Reveal(val item: Int, override val activeMs: Long, val cutTyping: Boolean, val cutSpeech: Boolean) : Event
    data class Decision(val item: Int, override val activeMs: Long, val option: Int?) : Event {
        constructor(item: Int, activeMs: Long, timeout: Boolean) : this(item, activeMs, if (timeout) null else 0)
        val timeout get() = option == null
    }
    data class Prompt(val ageMs: Long, val initialMs: Long, val remainingMs: Long, val untimed: Boolean)
    /** The line uses an exact ratio of sixths of nominal milliseconds, even after allowance edits. */
    data class Fuse(val prompt: Prompt, val remainingUnits: Long, val durationUnits: Long)

    data class Question(
        val item: Int, val openedAt: Long, val startUnits: Long, val deadlineUnits: Long,
        val initialMs: Long, val choices: Int
    )

    /** Trusted storage values. No host, monotonic origin or live decision receipt crosses the handoff. */
    data class Snapshot(
        val capMs: Long, val epochMinute: Long, val cues: List<Cue>, val history: List<Edit>,
        val events: List<Event>, val pendingCount: Int, val question: Question?,
        val progressUnits: Long, val activeMs: Long, val spentMs: Long, val typingMs: Long, val speechMs: Long
    )

    /** One slot bound to a visit and revision. Publish once and claim once, atomically. */
    interface Handoff {
        fun publish(snapshot: Snapshot): Boolean
        fun claim(): Snapshot?
    }

    private val cues = schedule.toList()
    init {
        require(capMs in 60_000..150_000)
        require(cues.all { it.item >= 0 && it.dueMs in 1..capMs })
        require(cues.map { it.item }.distinct().size == cues.size)
        require(cues.zipWithNext().all { (a, b) -> a.dueMs <= b.dueMs })
    }

    private val end = capMs * 6
    private val edits = mutableListOf(Edit(0, initial))
    private val rate get() = edits.last().rate
    private val events = mutableListOf<Event>()
    private val opened = mutableSetOf<Int>()
    private val pending = ArrayDeque<Decision>()
    private var next = 0
    private var question: Question? = null
    private val deadline get() = question?.deadlineUnits ?: end
    private var retired = false
    private var typing = 0L
    private var speech = 0L
    private var progress = 0L
    private var activeMs = 0L
    private var spentMs = 0L
    private var selected: Host? = null
    private var saved: Checkpoint? = null

    private fun realMs(units: Long): Long {
        val step = if (rate == Rate.Untimed) 6L else rate.units
        return (units + step - 1) / step
    }

    private fun span(): SpanState {
        val left = realMs(end - progress)
        return SpanState(spentMs + left, left, endsAt)
    }

    val entered = span()
    @Synchronized fun journal() = events.toList()
    @Synchronized fun history() = edits.toList()

    // Only the latest retained checkpoint may select a host, even when two payloads are equal.
    class Checkpoint internal constructor(val span: SpanState, val activeMs: Long, val rate: Rate)
    @Synchronized fun checkpoint() = saved ?: Checkpoint(span(), activeMs, rate).also { saved = it }

    /** A read-only UI check. A queued sample must still be the selected host's latest one. */
    @Synchronized fun current(host: Host, sample: Checkpoint? = null): Boolean =
        host === selected && (sample == null || sample === saved)

    @Synchronized fun restore(from: Checkpoint, nowMs: Long): Host? {
        if (retired || from !== saved || nowMs < 0) return null
        saved = null
        return Host(nowMs).also { selected = it }
    }

    /** Transfer the last sample. A refused write leaves the same checkpoint and host usable. */
    @Synchronized fun handoff(from: Checkpoint, slot: Handoff): Boolean {
        if (retired || from !== saved) return false
        val snapshot = Snapshot(capMs, endsAt.epochMinute, cues.toList(), history(), journal(), pending.size,
            question, progress, activeMs, spentMs, typing, speech)
        val host = selected
        selected = null
        retired = true
        if (slot.publish(snapshot)) return true
        retired = false
        selected = host
        return false
    }

    companion object {
        fun resume(slot: Handoff): RealtimeRun? {
            val state = slot.claim() ?: return null
            return RealtimeRun(state.capMs, StoryInstant(state.epochMinute), state.cues, state.history.first().rate).apply {
                edits.addAll(state.history.drop(1))
                for (event in state.events) when (event) {
                    is Reveal -> {
                        events.add(event)
                        next++
                    }
                    is Decision -> {
                        val receipt = event.copy()
                        events.add(receipt)
                        pending.addLast(receipt)
                        opened.add(receipt.item)
                    }
                }
                repeat(pending.size - state.pendingCount) { pending.removeFirst() }
                question = state.question
                state.question?.let { opened.add(it.item) }
                progress = state.progressUnits
                activeMs = state.activeMs
                spentMs = state.spentMs
                typing = state.typingMs
                speech = state.speechMs
            }
        }
    }

    private fun nextDue() = minOf(cues.getOrNull(next)?.dueMs?.times(6) ?: end, deadline)

    private fun decide(item: Int, at: Long, option: Int?) {
        val result = Decision(item, at, option)
        events.add(result)
        pending.addLast(result)
        question = null
    }

    private fun advance(target: Long, elapsedMs: Long) {
        while (progress < end && nextDue() <= target) {
            val due = nextDue()
            val delta = if (rate == Rate.Untimed) 0 else realMs(due - progress)
            while (next < cues.size && cues[next].dueMs * 6 == due) {
                events.add(Reveal(cues[next++].item, activeMs + delta, typing > delta, speech > delta))
                typing = 0
                speech = 0
            }
            if (question != null && deadline == due) decide(checkNotNull(question).item, activeMs + delta, null)
            if (due == end) break
        }
        typing = (typing - elapsedMs).coerceAtLeast(0)
        speech = (speech - elapsedMs).coerceAtLeast(0)
        spentMs += if (rate == Rate.Untimed) realMs(target - progress) else elapsedMs
        progress = target
        activeMs += elapsedMs
    }

    inner class Host internal constructor(private var previous: Long) {
        private fun sample(nowMs: Long): Boolean {
            if (selected !== this || nowMs < previous) return false
            val delta = nowMs - previous
            val elapsed = when {
                progress == end -> 0L
                rate == Rate.Untimed -> delta
                else -> minOf(delta, realMs(end - progress))
            }
            if (elapsed > Long.MAX_VALUE - activeMs) return false
            saved = null
            previous = nowMs
            advance(minOf(end, progress + elapsed * rate.units), elapsed)
            return true
        }

        fun hurry() = Unit
        fun tick(nowMs: Long): Boolean = synchronized(this@RealtimeRun) { sample(nowMs) }

        fun pause(nowMs: Long): Checkpoint? = synchronized(this@RealtimeRun) {
            if (!sample(nowMs)) return null
            selected = null
            checkpoint()
        }

        fun change(nowMs: Long, to: Rate): Boolean = synchronized(this@RealtimeRun) {
            if (!sample(nowMs) || progress == end) return false
            if (to != rate) edits.add(Edit(activeMs, to))
            true
        }

        fun play(nowMs: Long, typingMs: Long, speechMs: Long): Boolean = synchronized(this@RealtimeRun) {
            if (typingMs < 0 || speechMs < 0 || !sample(nowMs) || progress == end) return false
            typing = typingMs
            speech = speechMs
            true
        }

        fun open(nowMs: Long, item: Int, durationMs: Long = capMs) = open(nowMs, item, durationMs, 1)

        fun open(nowMs: Long, item: Int, durationMs: Long, choices: Int): Boolean = synchronized(this@RealtimeRun) {
            if (item < 0 || durationMs <= 0 || choices <= 0 || !sample(nowMs) || progress == end) return false
            if (question != null || !opened.add(item)) return false
            val due = minOf(end, progress + minOf(capMs, durationMs) * 6)
            question = Question(item, activeMs, progress, due, realMs(due - progress), choices)
            true
        }

        /** Sample once for the line, the spoken duration and the input guard. Expiry wins a tie. */
        fun fuse(nowMs: Long, item: Int): Fuse? = synchronized(this@RealtimeRun) {
            if (!sample(nowMs)) return null
            val open = question ?: return null
            if (item != open.item) return null
            val left = deadline - progress
            val prompt = Prompt(activeMs - open.openedAt, open.initialMs, realMs(left), rate == Rate.Untimed)
            Fuse(prompt, left, deadline - open.startUnits)
        }

        fun prompt(nowMs: Long, item: Int): Prompt? = fuse(nowMs, item)?.prompt

        fun choose(nowMs: Long, item: Int) = choose(nowMs, item, 0)

        /** A deliberate pass takes the timeout branch now. It never advances another due group. */
        fun choose(nowMs: Long, item: Int, option: Int?): Boolean = synchronized(this@RealtimeRun) {
            if (!sample(nowMs)) return false
            val open = question ?: return false
            if (item != open.item || (option != null && option !in 0..<open.choices)) return false
            decide(item, activeMs, option)
            true
        }

        fun letPass(nowMs: Long): Boolean = synchronized(this@RealtimeRun) {
            if (!sample(nowMs) || rate != Rate.Untimed || progress == end) return false
            advance(nextDue(), 0)
            true
        }

        /** The receipt transition belongs to this visit. Never accept an unbound numeric deadline. */
        fun consume(result: Decision): Boolean = synchronized(this@RealtimeRun) {
            if (selected !== this || pending.firstOrNull() !== result) return false
            pending.removeFirst()
            true
        }
    }
}
