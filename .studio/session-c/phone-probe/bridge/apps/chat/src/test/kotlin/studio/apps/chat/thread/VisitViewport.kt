package studio.apps.chat.thread

import studio.kernel.ThreadId

/** One observer per composed visit. All callbacks run on the UI thread. */
internal class VisitViewport(
    val tracking: ReadTracking,
    private val latest: () -> Set<Long>,
    private val observe: (ThreadId, Set<Long>, Long) -> Unit,
) {
    private var attached = true

    fun display(
        visible: Set<Long>,
        focused: Boolean,
        nowMs: Long,
    ) {
        if (!attached) return
        val batch = tracking.batch(visible, focused, nowMs, latest())
        tracking.report(batch) { observe(it.thread, it.visible, it.nowMs) }
    }

    fun close(nowMs: Long) {
        if (!attached) return
        attached = false
        val empty = tracking.batch(emptySet(), false, nowMs, emptySet())
        tracking.report(empty) { observe(it.thread, it.visible, it.nowMs) }
    }
}
