package studio.engine.director

// Neutral stand-in for the kernel type. Due offsets are precomputed by the binding.
data class StoryInstant(val minute: Int)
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
    data class Decision(val item: Int, override val activeMs: Long, val timeout: Boolean) : Event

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
    private var question: Int? = null
    private var deadline = end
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

    @Synchronized fun restore(from: Checkpoint, nowMs: Long): Host? {
        if (from !== saved || nowMs < 0) return null
        saved = null
        return Host(nowMs).also { selected = it }
    }

    private fun nextDue() = minOf(cues.getOrNull(next)?.dueMs?.times(6) ?: end, deadline)

    private fun decide(item: Int, at: Long, timeout: Boolean) {
        val result = Decision(item, at, timeout)
        events.add(result)
        pending.addLast(result)
        question = null
        deadline = end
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
            if (question != null && deadline == due) decide(checkNotNull(question), activeMs + delta, true)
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

        fun open(nowMs: Long, item: Int, durationMs: Long = capMs): Boolean = synchronized(this@RealtimeRun) {
            if (item < 0 || durationMs <= 0 || !sample(nowMs) || progress == end) return false
            if (question != null || !opened.add(item)) return false
            question = item
            deadline = minOf(end, progress + minOf(capMs, durationMs) * 6)
            true
        }

        fun choose(nowMs: Long, item: Int): Boolean = synchronized(this@RealtimeRun) {
            if (!sample(nowMs) || item != question) return false
            decide(item, activeMs, false)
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
