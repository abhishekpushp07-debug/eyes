package studio.apps.chat.live

import studio.kernel.StoryInstant

/** One per serial playback host. Navigation changes the visible route, never ownership. */
internal class DeadlineSlot {
    private var occurrence = 0L
    private var interaction = 0
    private var current: DeadlineStrip? = null
    private var surface: Surface? = null

    /** Called only on authoritative owner change, including a restore of the same visit. */
    fun replace(
        occurrence: Long,
        interaction: Int,
        totalMs: Long,
        remainingMs: Long,
        closesAt: StoryInstant?,
    ): DeadlineStrip {
        val next = DeadlineStrip(totalMs, remainingMs, closesAt)
        surface = null
        current?.retire()
        this.occurrence = occurrence
        this.interaction = interaction
        current = next
        return next
    }

    /** A hidden question supplies null even if the wait is still active. */
    fun visible(occurrence: Long, interaction: Int?): DeadlineStrip? =
        if (occurrence == this.occurrence && interaction == this.interaction) current else null

    /** Publish one route per mount. A hidden or mismatched route unmounts only its own source. */
    fun present(
        expected: DeadlineStrip,
        occurrence: Long,
        interaction: Int?,
        site: DeadlineStrip.Site,
    ): Surface? {
        if (current !== expected) return null
        surface = visible(occurrence, interaction)?.let { Surface(it, site) }
        return surface
    }

    inner class Surface(private val strip: DeadlineStrip, private val site: DeadlineStrip.Site) {
        val titleLabel: String?
            get() = if (surface === this && site == DeadlineStrip.Site.HEADER) strip.titleLabel else null

        fun draw(
            reduceMotion: Boolean,
            nowMs: () -> Long,
            hairline: (site: DeadlineStrip.Site, fraction: Float, alert: Boolean) -> Unit,
        ) {
            if (surface !== this) return
            strip.draw(site == DeadlineStrip.Site.HEADER, reduceMotion, nowMs) { at, fraction, alert ->
                // A synchronous clock read may navigate, lock or dispose the host.
                if (surface === this) hairline(at, fraction, alert)
            }
        }

        fun dispose() {
            if (surface === this) surface = null
        }
    }

    /** Capture the view at registration. A delayed close cannot retire a replacement. */
    fun close(expected: DeadlineStrip, exit: () -> Unit = {}) {
        if (current !== expected) return
        surface = null
        current = null
        expected.retire(exit)
    }
}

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
    inline fun draw(
        inQuestionThread: Boolean,
        reduceMotion: Boolean,
        nowMs: () -> Long,
        hairline: (site: Site, fraction: Float, alert: Boolean) -> Unit,
    ) {
        if (!live) return
        val active = run
        val now = if (active == null) origin else nowMs()
        if (!live || run !== active) return
        val elapsed = if (now <= origin) 0L else now - origin
        val left = if (elapsed < 0 || elapsed >= budget) 0L else minOf(confirmed, budget - elapsed)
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
