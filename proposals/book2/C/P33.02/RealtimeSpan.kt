package studio.script.model.ir

import studio.script.model.PacingProfile

data class RealtimeSpan(val fromIndex: Int, val untilStoryMinute: Int, val capMs: Long)
data class Due(val itemIndex: Int, val dueMs: Long)

/** Absolute story minutes on one resolved path. Null marks an untimed item. */
fun schedule(
    spans: List<RealtimeSpan>,
    storyMinutes: List<Int?>,
    profile: PacingProfile = PacingProfile()
): List<Due> {
    require(spans.size <= 1) { "VERIFY_SPAN_COUNT" }
    val span = spans.firstOrNull() ?: return emptyList()
    val pace = profile.realtime
    require(span.capMs in pace.allowedCapMs) { "VERIFY_SPAN_CAP" }
    val start = requireNotNull(storyMinutes.getOrNull(span.fromIndex)) { "VERIFY_SPAN_ANCHOR" }
    require(start >= 0 && span.untilStoryMinute >= start) { "VERIFY_SPAN_END" }

    val length = span.untilStoryMinute - start
    val result = mutableListOf(Due(span.fromIndex, 0))
    var previous = start
    for (index in span.fromIndex + 1 until storyMinutes.size) {
        val minute = storyMinutes[index]
        if (previous == span.untilStoryMinute && minute != previous) break
        if (minute == null) continue
        require(minute >= previous) { "VERIFY_SPAN_ORDER" }
        // Round each absolute offset up to prevent early delivery or cumulative drift.
        val offset = when {
            minute == start -> 0L
            minute >= span.untilStoryMinute -> span.capMs
            else -> ((minute - start) * span.capMs + length - 1) / length
        }
        // Fit untimed items into the available interval without delaying a timed cue.
        for (pending in result.last().itemIndex + 1 until index) {
            result.add(Due(pending, minOf(result.last().dueMs + pace.gapMs, offset)))
        }
        if (minute > span.untilStoryMinute) return result
        result.add(Due(index, offset))
        previous = minute
    }
    require(previous == span.untilStoryMinute) { "VERIFY_SPAN_END" }
    return result
}
