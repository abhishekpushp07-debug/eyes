package studio.surfaces.answer

/** One UI-thread answer bar. Cancel whenever the shown answer changes, retire on attempt departure. */
internal class FinalAnswer(
    commit: Boolean,
    warning: String,
    twoPress: Boolean = false,
    screenReader: Boolean = false,
) {
    enum class Mode { TAP, HOLD, TWO_PRESS }

    val mode = when {
        !commit -> Mode.TAP
        twoPress || screenReader -> Mode.TWO_PRESS
        else -> Mode.HOLD
    }
    val warning = warning.takeIf { commit }

    init { if (commit) require(warning.isNotBlank() && '\n' !in warning && '\r' !in warning) }

    class Hold
    private var hold: Hold? = null
    private var started = 0L
    private var last = 0L
    private var complete: (() -> Boolean)? = null
    private var closed = false
    private var writing = false

    var armed = false
        private set
    var ring = 0f
        private set

    fun cancel() {
        armed = false
        hold = null
        complete = null
        ring = 0f
    }

    fun depart() {
        closed = true
        cancel()
    }

    /** One completed activation, never a key repeat or a pointer down. */
    fun press(send: () -> Boolean): Boolean {
        if (closed || writing || mode == Mode.HOLD) return false
        if (mode == Mode.TWO_PRESS && !armed) {
            armed = true
            return true
        }
        armed = false
        return submit(send)
    }

    /** Capture this preview at pointer down. The host supplies monotonic elapsed milliseconds. */
    fun down(nowMs: Long, heavy: () -> Unit, send: () -> Boolean): Hold? {
        if (closed || writing || mode != Mode.HOLD || hold != null || nowMs < 0) return null
        started = nowMs
        last = nowMs
        complete = {
            val sent = submit(send)
            if (sent) heavy() else ring = 0f
            sent
        }
        return Hold().also { hold = it }
    }

    /** Tick while held and once on release. A stale pointer cannot cancel or finish a newer hold. */
    fun advance(ticket: Hold, nowMs: Long, released: Boolean = false): Boolean {
        if (ticket !== hold) return false
        val elapsed = nowMs - started
        if (nowMs < last || (released && elapsed < HOLD_MS)) {
            cancel()
            return false
        }
        last = nowMs
        ring = elapsed.coerceAtMost(HOLD_MS).toFloat() / HOLD_MS
        if (elapsed < HOLD_MS) return false
        val finish = checkNotNull(complete)
        hold = null
        complete = null
        return finish()
    }

    private fun submit(send: () -> Boolean): Boolean {
        writing = true
        // A throw may follow a write. Only a definite refusal on a live attempt permits retry.
        val accepted = send()
        if (accepted) closed = true
        writing = false
        return accepted
    }

    private companion object {
        const val HOLD_MS = 400L
    }
}
