package studio.media.haptics

import studio.media.tension.Band

/** Evaluate at frame time. Never replay missed beats after an interruption. */
internal class Heartbeat(
    private val pulse: () -> Boolean,
    private val cancel: () -> Unit,
) {
    private var start: Long? = null
    private var next = FIRST
    private var sounding = false

    fun tick(
        now: Long,
        band: Band,
        level: Float,
        touching: Boolean,
        busy: Boolean,
    ) {
        if (band != Band.PEAK) {
            start = null
            silence()
            return
        }
        val age = now - entry(now)
        val interrupted = touching || busy
        if (age >= LIMIT || interrupted) silence()
        if (age >= LIMIT || now < next) return
        val interval = period(level)
        val skipped = (now - next) / interval
        next += (skipped + NEXT) * interval
        if (interrupted || fading(age, interval)) return
        // A longer native ring can outlive its fallback. Never cancel it on a rejected beat.
        sounding = pulse() || sounding
    }

    private fun entry(now: Long): Long =
        start ?: now.also {
            start = it
            next = it
        }

    private fun fading(
        age: Long,
        interval: Long,
    ): Boolean = age >= FADE && (age - FADE) / interval % ALTERNATE == ODD

    fun silence() {
        if (sounding) cancel()
        sounding = false
    }

    companion object {
        private const val ENTER = 0.75f
        private const val SLOW = 1_100L
        private const val FAST = 750L
        private const val FADE = 16_000L
        private const val LIMIT = 20_000L

        fun period(level: Float): Long {
            val fraction = (level.coerceIn(ENTER, FULL) - ENTER) / (FULL - ENTER)
            return SLOW - ((SLOW - FAST) * fraction).toLong()
        }
    }
}

private const val FIRST = 0L
private const val ODD = 1L
private const val ALTERNATE = 2L
private const val FULL = 1f
private const val NEXT = 1
