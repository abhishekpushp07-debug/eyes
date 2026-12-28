package studio.script.compiler.bind

fun main() {
    val start = Step(10, 100)
    val question = Step(11, 101, question = Blocking(true))
    val end = Step(12, 102, fallbackMs = 10_000)
    val straight = Route(1, listOf(start, question, end))
    val late = Route(2, listOf(Step(9, 99, away = true), start, Step(13, 103, away = true)))
    val absent = Route(3, listOf(end))

    fun bind(vararg routes: Route) = bindRealtime(10, 102, 120_000, routes.toList()) { route, index ->
        route.id == 1 && index == 1
    }
    val immediate = bind(Route(5, listOf(start.copy(minute = 102)))).single()
    check(immediate.lengthMs == 0L && immediate.largestGapMs == 0L)
    val reports = bind(absent, late, straight)
    check(reports.map { it.route } == listOf(2, 1))
    check(reports.map { it.largestGapMs } == listOf(120_000L, 60_000L))
    check(reports.all { it.lengthMs == 120_000L })
    check(reports.last().cues.map { it.dueMs } == listOf(0L, 60_000L, 120_000L))
    fun reject(code: String, route: Route) {
        val failure = runCatching { bind(route) }.exceptionOrNull()
        check(failure is IllegalArgumentException && failure.message == code) { "$code got $failure" }
    }
    fun middle(item: Step) = Route(1, listOf(start, item, end))
    reject("BIND_SPAN_AWAY_INSIDE", middle(question.copy(away = true)))
    reject("BIND_SPAN_RETRY_INSIDE", middle(question.copy(question = Blocking(false))))
    reject("BIND_SPAN_VIEW_INSIDE", middle(question.copy(whileViewing = true)))
    reject("BIND_SPAN_FALLBACK", middle(question.copy(fallbackMs = 10_001)))
    reject("BIND_SPAN_DEADLINE", middle(question.copy(question = Blocking(true, 0))))
    reject("BIND_SPAN_TIMEOUT", straight.copy(id = 4))
    reject("BIND_SPAN_ANCHOR", absent)
    reject("BIND_SPAN_REPEAT", middle(start))
    reject("BIND_SPAN_TERMINAL_QUESTION", middle(question.copy(minute = 102)))
    reject("BIND_SPAN_TERMINAL_QUESTION", Route(1, listOf(start.copy(minute = 102, question = Blocking(true)))))
    reject("VERIFY_SPAN_END", Route(1, listOf(start, question)))
    check(runCatching { bind(straight, late.copy(steps = listOf(start, question, end))) }
        .exceptionOrNull()?.message == "BIND_SPAN_TIMEOUT")
    println("3 bound routes including immediate end, 1 absent anchor skipped, 12 rejected inputs passed")
}
