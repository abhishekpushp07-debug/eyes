package studio.ui.phone.notify

/** One per playback. The center owns eligibility, ordering, dismissal and the shade. */
internal class PatientBanners<C : Any>(
    private val recommend: (Int) -> Int,
    initial: NotificationCenter<C> = NotificationCenter(),
) {
    var center = initial
        private set
    var deadlineMs: Long? = null
        private set
    private var last = Long.MIN_VALUE
    private var solo = 0
    private var queued = 0
    private var retired = false
    private var awaitingHolds = false

    /** Same playback and clock, fresh display. Old gestures and timers belong to the old adapter. */
    fun rebind(now: Long, recommend: (Int) -> Int): PatientBanners<C>? {
        if (retired || now < 0 || now < last) return null
        retired = true
        deadlineMs = null
        val next = PatientBanners(recommend, center)
        next.last = now
        next.solo = solo
        next.queued = queued
        next.awaitingHolds = center.queue.active != null
        next.schedule(null, null)
        return next
    }

    /** Null means the new surface cannot yet report both focus and touch. */
    fun advance(
        selection: NoticeSelection<C>,
        now: Long,
        window: BannerWindow? = if (awaitingHolds) null else BannerWindow(),
        touching: Long? = null,
    ): NotificationCenter<C> {
        if (retired || now < 0 || now < last) return center
        last = now
        val before = center.queue.active
        // Collect candidates before deciding whether the replacement interval applies.
        center = center.advance(selection, now, (window ?: BannerWindow()).copy(accessibilityFocus = before))
        awaitingHolds = window == null && center.queue.active != null
        if (before != center.queue.active) reset()
        schedule(window, touching)
        if (window != null && deadlineMs?.let { now >= it } == true) {
            center = center.advance(selection, now, window)
            reset()
            schedule(window, touching)
        }
        return center
    }

    private fun reset() {
        solo = 0
        queued = 0
    }

    private fun schedule(window: BannerWindow?, touching: Long?) {
        deadlineMs = null
        val queue = center.queue
        val base = ((queue.deadlineMs() ?: return) - queue.shownAtMs).toInt()
        val prior = if (queue.pending.isEmpty()) solo else queued
        val duration = maxOf(base, prior, recommend(base))
        if (retired) return
        if (queue.pending.isEmpty()) solo = duration else queued = duration
        if (duration > base) {
            solo = maxOf(solo, duration)
            queued = maxOf(queued, duration)
        }
        if (queue.shownAtMs > Long.MAX_VALUE - duration) return
        if (window != null && queue.active != window.accessibilityFocus && queue.active != touching) {
            deadlineMs = queue.shownAtMs + duration
        }
    }
}

/** One per batch. Pass the returned elapsed time to the original visible() and ticks(). */
internal class PatientBurst(private val burst: BannerBurst, private val recommend: (Int) -> Int) {
    private val end = burst.collapseAtMs
    private val newest = burst.visible(end - 1).firstOrNull()?.index ?: 0
    private val arrival = if (newest == 0) 0L else burst.nextAtMs(newest - 1)
    private var last = -1L
    private var pausedAt: Long? = null
    private var paused = 0L
    private var duration = 0
    var elapsedMs = -1L
        private set
    var nextAtMs: Long? = null
        private set

    fun advance(elapsed: Long, focused: Boolean = false, touching: Boolean = false): Long {
        if (elapsed < 0 || elapsed < last || elapsedMs >= end) return elapsedMs
        last = elapsed
        if (end == 0L) {
            elapsedMs = 0
            return elapsedMs
        }
        val base = (end - arrival).toInt()
        duration = maxOf(duration, base, recommend(base))
        if (focused || touching) {
            // Protect earlier rows from eviction and resume the remaining arrivals on release.
            elapsedMs = elapsedMs.coerceAtLeast(0)
            if (elapsedMs < arrival && pausedAt == null) pausedAt = elapsedMs + paused
            nextAtMs = null
            return elapsedMs
        }
        pausedAt?.let { paused += elapsed - it }
        pausedAt = null
        val progress = elapsed - paused
        val deadline = arrival + duration
        elapsedMs = if (progress >= deadline) end else minOf(progress, end - 1)
        val next = when {
            progress >= deadline -> null
            progress >= arrival -> deadline
            else -> burst.nextAtMs(burst.visible(progress).first().index)
        }
        nextAtMs = next?.takeIf { it <= Long.MAX_VALUE - paused }?.plus(paused)
        return elapsedMs
    }
}
