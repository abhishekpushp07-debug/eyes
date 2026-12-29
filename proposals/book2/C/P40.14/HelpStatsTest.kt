package studio.engine

import studio.engine.query.HelpStats
import studio.engine.query.HelpStats.*

fun main() {
    val stats = HelpStats(1)
    val first = Visit(10, 7)
    val next = Visit(10, 8)
    check(stats.open(first, 50))
    check(!stats.open(next, 50))
    check(!stats.accept(first.copy(interaction = 11), 0, Kind.Kind))
    check(!stats.accept(first, 1, Kind.Kind))
    check(stats.accept(first, 0, Kind.Kind))
    check(!stats.accept(first, 0, Kind.Options))
    check(stats.accept(first, 1, Kind.Options))
    check(!stats.accept(first, 2, Kind.Options))
    check(!stats.answer(first, 49, 2, true, false))
    check(stats.questions().isEmpty())
    check(stats.answer(first, 70, 2, true, false))
    check(!stats.answer(first, 71, 0, false, false))
    check(!stats.open(first, 71))
    val two = listOf(Kind.Kind, Kind.Options)
    check(stats.questions() == mapOf(first to Question(2, two, true, false, 20)))
    check(stats.open(next, 100))
    check(!stats.accept(first, 0, Kind.Written))
    check(stats.accept(next, 0, Kind.Options))
    check(stats.answer(next, 100, 0, false, true))
    check(stats.totals() == Totals(2, mapOf(Kind.Kind to 1, Kind.Options to 2), 1, 1, 20))
    val other = HelpStats(2)
    check(other.open(first, 0))
    val all = listOf(Kind.Written, Kind.Written, Kind.Kind, Kind.Place)
    all.forEachIndexed { index, kind -> check(other.accept(first, index, kind)) }
    check(other.answer(first, 17, 1, false, false))
    check(other.questions()[first] == Question(1, all, false, false, 17))
    check(stats.questions()[first]?.steps == two)
    println("P40.14 two episodes, three visits, seven accepted steps, stale and duplicate receipts rejected")
}
