package studio.script.model.ir

import studio.script.model.PacingProfile

private fun rejects(message: String, attempt: () -> Unit) {
    val error = runCatching(attempt).exceptionOrNull()
    check(error is IllegalArgumentException && error.message == message)
}

fun main() {
    val default = PacingProfile().realtime
    check(default.allowedCapMs == 60_000L..150_000L && default.defaultCapMs == 120_000L)
    val span = RealtimeSpan(1, 102, default.defaultCapMs)
    val minutes = listOf(null, 100, 101, 102, 103)
    check(schedule(emptyList(), minutes).isEmpty())
    check(schedule(listOf(span), minutes) == listOf(Due(1, 0), Due(2, 60_000), Due(3, 120_000)))
    rejects("VERIFY_SPAN_COUNT") { schedule(listOf(span, span), minutes) }
    for (cap in listOf(59_999L, 150_001L, 200_000L)) {
        rejects("VERIFY_SPAN_CAP") { schedule(listOf(span.copy(capMs = cap)), minutes) }
        check(runCatching { PacingProfile.Realtime(cap) }.exceptionOrNull() is IllegalArgumentException)
    }
    rejects("VERIFY_SPAN_ANCHOR") { schedule(listOf(span.copy(fromIndex = 0)), minutes) }
    rejects("VERIFY_SPAN_END") { schedule(listOf(span.copy(untilStoryMinute = 99)), minutes) }
    rejects("VERIFY_SPAN_END") { schedule(listOf(span), minutes.take(3)) }
    rejects("VERIFY_SPAN_ORDER") { schedule(listOf(span), listOf(null, 100, 101, 100, 102)) }

    fun offsets(end: Int, cap: Long, vararg path: Int?): List<Long> {
        val schedule = schedule(listOf(RealtimeSpan(0, end, cap)), path.toList(), PacingProfile(
            PacingProfile.Realtime(gapMs = 500)
        ))
        check(schedule.map { it.itemIndex } == schedule.indices.toList())
        return schedule.map { it.dueMs }
    }
    check(offsets(2, 60_000, 0, 0, null, 1, 1, 2, 2, null, 3) ==
        listOf(0L, 0L, 500L, 30_000L, 30_000L, 60_000L, 60_000L))
    check(offsets(3, 60_001, 0, 1, 2, 3) == listOf(0L, 20_001L, 40_001L, 60_001L))
    check(offsets(200, 60_000, 0, null, null, 1, null, 201) == listOf(0L, 300L, 300L, 300L, 800L))
    check(offsets(1, 150_000, 1, 1, 2) == listOf(0L, 0L))
    check(offsets(Int.MAX_VALUE, 150_000, 0, Int.MAX_VALUE - 1, Int.MAX_VALUE) ==
        listOf(0L, 150_000L, 150_000L))
    println("P33.02 PASS profile, count, cap, anchor, order, endpoints, ties, gaps, rounding, large minutes")
}
