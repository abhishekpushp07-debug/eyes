package studio.ui.phone.shell

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Rate
import studio.engine.director.SpanState

/** One status-bar slot per retained visit. Only the selected director owner supplies samples. */
class SpanClock private constructor(
    private val firstMinute: Long,
    entered: SpanState,
    initialRate: Rate,
    private val describe: (time: String, end: String) -> String,
    private val tick: () -> Unit,
    private val visit: RealtimeRun?
) {
    data class Label(val time: String, val end: String, val alertEnd: Boolean, val description: String)

    constructor(
        firstMinute: Long, entered: SpanState, initialRate: Rate,
        describe: (time: String, end: String) -> String, tick: () -> Unit
    ) : this(firstMinute, entered, initialRate, describe, tick, null)

    constructor(
        firstMinute: Long, run: RealtimeRun,
        describe: (time: String, end: String) -> String, tick: () -> Unit
    ) : this(firstMinute, run.entered, run.history().first().rate, describe, tick, run)

    private val end = entered.endsAt.epochMinute
    private val length = end - firstMinute
    private val capMs = entered.totalMs / initialRate.allowance()
    private var elapsedMs = 0L
    private var remainingSeconds = length * 60L
    private var minute = -1L
    var label: Label? = null
        private set

    init {
        require(firstMinute in 0L..end && capMs in 60_000..150_000)
        require(length <= Long.MAX_VALUE / 60 / capMs)
        // A replacement inherits the displayed second, so its first sample cannot replay that tick.
        val current = visit?.checkpoint()
        update(current?.span ?: entered, current?.rate ?: initialRate, false)
    }

    private fun Rate.allowance() = if (this == Rate.Untimed) 1L else Rate.Standard.units / units

    private fun time(at: Long): String {
        val hour = (at / 60 % 24).toString().padStart(2, '0')
        return hour + ":" + (at % 60).toString().padStart(2, '0')
    }

    fun sample(host: RealtimeRun.Host, state: RealtimeRun.Checkpoint, haptics: Boolean): Boolean {
        if (visit?.current(host, state) != true) return false
        update(state.span, state.rate, haptics)
        return true
    }

    fun sample(span: SpanState?, rate: Rate, haptics: Boolean) {
        if (visit == null) update(span, rate, haptics)
    }

    private fun update(span: SpanState?, rate: Rate, haptics: Boolean) {
        if (span == null || span.remainingMs == 0L || length == 0L) {
            elapsedMs = capMs
            label = null
            return
        }
        // A rate edit rescales only the remainder. Round it up as in the director and the bound cue schedule.
        val scale = rate.allowance()
        val progress = capMs - (span.remainingMs + scale - 1) / scale
        if (span.endsAt.epochMinute != end || progress !in elapsedMs..<capMs) return
        elapsedMs = progress
        val timed = rate != Rate.Untimed
        val seconds = length * 60L - elapsedMs * length * 60 / capMs
        val mark = seconds in 1..5 || (seconds in 10..50 && seconds % 10 == 0L)
        val request = mark && seconds < remainingSeconds && haptics && timed && label?.alertEnd == true
        remainingSeconds = seconds
        val current = firstMinute + elapsedMs * length / capMs
        if (minute != current || label?.alertEnd != timed) {
            minute = current
            val now = time(current)
            val until = time(end)
            label = Label(now, until, timed, describe(now, until))
        }
        if (request) tick()
    }

    /** Draw a clockwise one-dp stroke in the clock slot. The arc has no separate semantics. */
    fun draw(reduceMotion: Boolean, arc: (startDegrees: Float, sweepDegrees: Float, strokeDp: Float) -> Unit) {
        if (label?.alertEnd != true) return
        val offset = elapsedMs * length % capMs
        val sweep = if (reduceMotion) (offset * 6 / capMs) * 60f else (offset * 360.0 / capMs).toFloat()
        arc(-90f, sweep, 1f)
    }
}
