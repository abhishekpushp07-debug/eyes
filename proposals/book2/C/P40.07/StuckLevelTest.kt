package studio.engine

import studio.engine.query.*

fun main() {
    val table = GuidanceTable(missLimit = 4)
    fun facts(ms: Long, misses: Int = 0) = StuckFacts(ms, misses, 0, 0, 0)
    val cases = listOf(
        facts(0) to 0, facts(1) to 0, facts(24_999) to 0, facts(25_000) to 1, facts(25_001) to 1,
        facts(59_999) to 1, facts(60_000) to 2, facts(60_001) to 2, facts(119_999) to 2, facts(120_000) to 3,
        facts(120_001) to 3, facts(0, 1) to 1, facts(0, 2) to 2, facts(0, 3) to 2, facts(0, 4) to 3,
        facts(0, 5) to 3, facts(24_999, 2) to 2, facts(25_000, 4) to 3, facts(60_000, 1) to 2, facts(120_000, 1) to 3
    )
    for ((input, expected) in cases + cases.reversed()) {
        check(stuckLevel(input, table) == expected) { "Unexpected level for $input" }
    }

    val spans = listOf(WaitSpan(24_999, true), WaitSpan(180_000, false), WaitSpan(1, true))
    fun replay() = (0..spans.size).map { stuckForQuestion(true, spans.take(it), facts(0), table) }
    val first = replay()
    check(first == listOf(0, 0, 0, 1))
    check(stuckForQuestion(false, spans, facts(0, 4), table) == 0)
    check(replay() == first)
    check(stuckForQuestion(true, spans.drop(1), facts(24_999), table) == 1)
    check(stuckForQuestion(true, listOf(WaitSpan(Long.MAX_VALUE, true)), facts(1), table) == 3)

    val signals = SignalThresholds(1, 2, 3)
    val custom = GuidanceTable(1, 500, 1_000, 1_500, signals, signals, signals)
    check(stuckLevel(facts(0).copy(appsOpened = 50, emptySearches = 50, hintSteps = 50), table) == 0)
    check(stuckLevel(facts(0, 1), custom) == 3)
    check(stuckLevel(facts(1_000), custom) == 2)
    check(stuckLevel(facts(0).copy(appsOpened = 1), custom) == 1)
    check(stuckLevel(facts(0).copy(emptySearches = 2), custom) == 2)
    check(stuckLevel(facts(0).copy(hintSteps = 3), custom) == 3)
    println("P40.07 PASS 20 cases forward and reverse, pause, answer, replay, resume, overflow, 3 profile signals")
}
