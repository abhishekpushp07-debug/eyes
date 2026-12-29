package studio.apps.chat.live

import studio.kernel.StoryInstant

/** UI thread, one instance per wait. Both surfaces draw the same anchor. */
internal class DeadlineStrip(
    private val totalMs: Long,
    remainingMs: Long,
    closesAt: StoryInstant?,
) {
    enum class Site { HEADER, QUESTION_BAR }

    private var live = true
    private var run: Any? = null
    private var origin = Long.MIN_VALUE
    private var budget = remainingMs
    private var confirmed = remainingMs
    private val label = closesAt?.clock?.format()

    init {
        require(remainingMs in 0..totalMs)
    }

    /** Static label slot beside the title. A seconds-only wait has no story clock label. */
    val titleLabel: String?
        get() = if (live) label else null

    /** Initial publication, pause or resume. The saved position is silent, even at a tick. */
    fun anchor(nowMs: Long, remainingMs: Long, capturedRun: Any?) {
        if (!live || nowMs < origin || remainingMs !in 0..confirmed) return
        origin = nowMs
        budget = remainingMs
        confirmed = remainingMs
        run = capturedRun
    }

    /** Use the active owner's committed progress at a tick boundary. Never vibrate from draw. */
    fun checkpoint(capturedRun: Any?, remainingMs: Long): String? {
        if (capturedRun == null || capturedRun !== run || remainingMs !in 0..confirmed) return null
        val before = confirmed
        confirmed = remainingMs
        if (remainingMs == 0L) return null
        val crossed = totalMs / 5 in remainingMs until before || totalMs / 10 in remainingMs until before
        return if (crossed) "tick" else null
    }

    /** Call inside the draw pass. Invalidate this layer alone while running. */
    fun draw(
        inQuestionThread: Boolean,
        reduceMotion: Boolean,
        nowMs: () -> Long,
        hairline: (site: Site, fraction: Float, alert: Boolean) -> Unit,
    ) {
        if (!live) return
        val now = if (run == null) origin else nowMs()
        val elapsed = if (now <= origin) 0L else now - origin
        val left = if (elapsed < 0 || elapsed >= budget) 0L else budget - elapsed
        val fraction = when {
            left == 0L -> 0f
            reduceMotion -> {
                // Round up so the line never empties early. Split before multiplying to avoid overflow.
                val tenths = (1..10).first { left <= totalMs / 10 * it + totalMs % 10 * it / 10 }
                tenths / 10f
            }
            else -> (left.toDouble() / totalMs).toFloat()
        }
        hairline(if (inQuestionThread) Site.HEADER else Site.QUESTION_BAR, fraction, left <= totalMs / 5)
    }

    /** Discard stale callbacks silently on replacement. Supply the standard exit on committed close. */
    fun retire(onExit: () -> Unit = {}) {
        if (!live) return
        live = false
        run = null
        onExit()
    }
}
