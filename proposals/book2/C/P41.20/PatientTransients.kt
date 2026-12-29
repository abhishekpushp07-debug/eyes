package studio.ui.phone.notify

/** One display lifetime. Send monotonic samples on timer, accessibility focus and pointer changes. */
class PatientTransients(private val recommendedTimeoutMs: (Int) -> Int) {
    class Lifetime internal constructor(
        private val startMs: Long,
        private val baseMs: Int,
        private val durationMs: Int,
        private val banner: Boolean,
        private val expire: () -> Unit,
    ) {
        private var lastMs = startMs
        private var hasFocus = false
        private var hasContact = false
        var visible = true
            private set
        var nextCheckMs: Long? = durationMs.toLong()
            private set

        fun tick(nowMs: Long) = update(nowMs, hasFocus, hasContact)
        fun focus(nowMs: Long, focused: Boolean) = update(nowMs, focused, hasContact)
        fun contact(nowMs: Long, touching: Boolean) = update(nowMs, hasFocus, touching)

        /** Same presentation and state owner, new display host. Preserve time already granted and both holds. */
        fun rebind(host: PatientTransients, nowMs: Long): Lifetime? {
            if (!visible || nowMs < lastMs) return null
            val duration = maxOf(durationMs, host.recommendedTimeoutMs(baseMs))
            if (!visible || nowMs < lastMs) return null
            close()
            val next = Lifetime(startMs, baseMs, duration, banner, expire)
            next.update(nowMs, hasFocus, hasContact)
            return next.takeIf { it.visible }
        }

        /** Full snapshot. Use tick, focus and contact when events arrive separately. */
        fun update(nowMs: Long, focused: Boolean = false, touching: Boolean = false) {
            if (!visible || nowMs < lastMs) return
            lastMs = nowMs
            hasFocus = focused
            hasContact = touching
            val left = durationMs - (nowMs - startMs)
            nextCheckMs = left.takeIf { it > 0 }
            if (left > 0 || banner && (focused || touching)) return
            close()
            expire()
        }

        /** Invalidate the old timer when the owner leaves, confirms or binds a different target. */
        fun close() {
            visible = false
            nextCheckMs = null
        }
    }

    private fun lifetime(startMs: Long, baseMs: Int, banner: Boolean, expire: () -> Unit): Lifetime {
        require(startMs >= 0 && baseMs > 0)
        return Lifetime(startMs, baseMs, maxOf(baseMs, recommendedTimeoutMs(baseMs)), banner, expire)
    }

    fun <T : Any> banner(item: T, startMs: Long, baseMs: Int, keepInShade: (T) -> Unit) =
        lifetime(startMs, baseMs, true) {}.also { keepInShade(item) }

    fun <T : Any> line(item: T, startMs: Long, baseMs: Int, keepInConversation: (T) -> Unit) =
        lifetime(startMs, baseMs, false) {}.also { keepInConversation(item) }

    fun coachMark(startMs: Long, baseMs: Int) = lifetime(startMs, baseMs, false) {}

    /** For an already armed owner without its own timer. Never arms or confirms. */
    fun armedTimeout(startMs: Long, baseMs: Int, cancel: () -> Unit) = lifetime(startMs, baseMs, false, cancel)
}
