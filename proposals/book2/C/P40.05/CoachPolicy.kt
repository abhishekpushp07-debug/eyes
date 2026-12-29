package studio.surfaces.guide

enum class Guidance { Full, Light, Off }

/** Idle time belongs to the foreground question, excluding time covered by settings. */
data class CoachContext(
    val idleMs: Long,
    val guidance: Guidance = Guidance.Full,
    val stuck: Int = 0,
    val lineArriving: Boolean = false,
    val hold: Boolean = false,
    val deadline: Boolean = false,
    val realTime: Boolean = false,
    val call: Boolean = false,
    val touched: Boolean = false,
    val anotherMarkVisible: Boolean = false,
    val promptSpoken: Boolean = true
) {
    init { require(idleMs >= 0 && stuck in 0..3) }

    /** Both the question and the completed read need six idle seconds on the same clock. */
    fun afterRead(nowMs: Long, spokenAtMs: Long?): CoachContext {
        if (spokenAtMs == null || spokenAtMs < 0 || nowMs < spokenAtMs) {
            return copy(idleMs = 0, promptSpoken = false)
        }
        return copy(idleMs = minOf(idleMs, nowMs - spokenAtMs))
    }
}

/** One controller per open prompt. The host persists a demonstration on the first visible frame. */
class CoachPolicy(private val recordShown: () -> Unit) {
    private enum class State { Waiting, Claiming, Visible, Finished }
    private var state = State.Waiting

    fun close() {
        state = State.Finished
    }

    fun visible(
        context: CoachContext,
        firstTime: Boolean,
        returning: Boolean = false,
        claim: () -> Boolean = { true }
    ): Boolean {
        if (state == State.Finished) return false
        with(context) {
            val safe = !touched && !lineArriving && !hold && !deadline && !realTime && !call &&
                !anotherMarkVisible && promptSpoken && guidance != Guidance.Off
            val eligible = safe && (!(returning || guidance == Guidance.Light) || stuck >= 2)
            if (!eligible) {
                if (touched || state != State.Waiting) close()
                return false
            }
            if (state != State.Waiting) return state == State.Visible
            if (!firstTime || idleMs < 6_000) return false
            // Either callback may synchronously trigger a frame or retire this prompt.
            state = State.Claiming
            val reserved = try {
                claim()
            } finally {
                if (state == State.Claiming) state = State.Waiting
            }
            if (!reserved || state == State.Finished) {
                close()
                return false
            }
            state = State.Visible
            recordShown()
            return state == State.Visible
        }
    }
}
