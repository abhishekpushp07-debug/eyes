package studio.script.compiler.bind

import studio.script.model.ir.Due
import studio.script.model.ir.RealtimeSpan
import studio.script.model.ir.schedule

data class Blocking(val commit: Boolean, val deadlineMs: Long? = null)
data class Step(
    val id: Int,
    val minute: Int?,
    val away: Boolean = false,
    val whileViewing: Boolean = false,
    val fallbackMs: Long = 0,
    val question: Blocking? = null
)
data class Route(val id: Int, val steps: List<Step>)
data class SpanReport(val route: Int, val lengthMs: Long, val cues: List<Due>, val largestGapMs: Long)

/** Routes are supplied by the path enumerator. Timeout proof must refer to this route and occurrence. */
fun bindRealtime(
    anchor: Int,
    untilMinute: Int,
    capMs: Long,
    routes: List<Route>,
    timeoutAccepted: (Route, Int) -> Boolean
): List<SpanReport> {
    require(routes.distinctBy { it.id }.size == routes.size) { "BIND_SPAN_ROUTE" }
    val reports = routes.mapNotNull { route ->
        val steps = route.steps
        val start = steps.indexOfFirst { it.id == anchor }
        if (start < 0) return@mapNotNull null
        require(start == steps.indexOfLast { it.id == anchor }) { "BIND_SPAN_REPEAT" }
        val span = RealtimeSpan(start, untilMinute, capMs)
        val cues = schedule(listOf(span), steps.map { it.minute })
        val length = if (steps[start].minute == untilMinute) 0L else capMs
        var previous = 0L
        var gap = 0L
        for (cue in cues) {
            val step = steps[cue.itemIndex]
            require(!step.away) { "BIND_SPAN_AWAY_INSIDE" }
            require(!step.whileViewing) { "BIND_SPAN_VIEW_INSIDE" }
            require(step.fallbackMs in 0..10_000L) { "BIND_SPAN_FALLBACK" }
            step.question?.let { q ->
                require(q.commit) { "BIND_SPAN_RETRY_INSIDE" }
                require(cue.dueMs < length) { "BIND_SPAN_TERMINAL_QUESTION" }
                require(q.deadlineMs == null || q.deadlineMs > 0) { "BIND_SPAN_DEADLINE" }
                require(timeoutAccepted(route, cue.itemIndex)) { "BIND_SPAN_TIMEOUT" }
            }
            gap = maxOf(gap, cue.dueMs - previous)
            previous = cue.dueMs
        }
        SpanReport(route.id, length, cues, maxOf(gap, length - previous))
    }
    require(reports.isNotEmpty()) { "BIND_SPAN_ANCHOR" }
    return reports
}
