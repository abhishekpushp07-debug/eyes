package studio.surfaces.answer

/** One UI-thread answer bar. Cancel whenever the shown answer changes, retire on attempt departure. */
internal class FinalAnswer(
    commit: Boolean,
    warning: String,
    twoPress: Boolean = false,
    screenReader: Boolean = false,
    private val currentPreview: () -> Any? = { Unbound },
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
    private var captured: Any? = null
    private var revision = 0L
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
        revision++
        armed = false
        captured = null
        hold = null
        complete = null
        ring = 0f
    }

    fun depart() {
        closed = true
        cancel()
    }

    /** Use a fresh identity on every edit or return from an overlay. Null means no live preview. */
    private fun current(shown: Any?): Boolean {
        if (writing) return false
        val before = revision
        writing = true
        val live = try {
            currentPreview()
        } catch (failure: Throwable) {
            cancel()
            throw failure
        } finally {
            writing = false
        }
        if (before != revision) return false
        if (captured != null && captured !== live) cancel()
        return shown != null && shown === live
    }

    fun press(send: () -> Boolean) = press(Unbound, send)

    /** One completed activation, never a key repeat or a pointer down. */
    fun press(preview: Any, send: () -> Boolean): Boolean {
        if (closed || mode == Mode.HOLD || !current(preview)) return false
        if (mode == Mode.TWO_PRESS && !armed) {
            captured = preview
            armed = true
            return true
        }
        cancel()
        return submit(send)
    }

    fun down(nowMs: Long, heavy: () -> Unit, send: () -> Boolean) = down(Unbound, nowMs, heavy, send)

    /** Capture this preview at pointer down. The host supplies monotonic elapsed milliseconds. */
    fun down(preview: Any, nowMs: Long, heavy: () -> Unit, send: () -> Boolean): Hold? {
        if (closed || mode != Mode.HOLD || nowMs < 0 || !current(preview) || hold != null) return null
        captured = preview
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
        if (ticket !== hold || !current(captured)) return false
        val elapsed = nowMs - started
        if (nowMs < last || (released && elapsed < HOLD_MS)) {
            cancel()
            return false
        }
        last = nowMs
        ring = elapsed.coerceAtMost(HOLD_MS).toFloat() / HOLD_MS
        if (elapsed < HOLD_MS) return false
        val finish = checkNotNull(complete)
        captured = null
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

    private object Unbound

    private companion object {
        const val HOLD_MS = 400L
    }
}
