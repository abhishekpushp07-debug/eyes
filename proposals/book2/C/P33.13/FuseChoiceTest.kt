package studio.surfaces

import studio.surfaces.card.FuseChoice
import studio.surfaces.card.FuseChoice.Exit.*
import studio.surfaces.card.FuseChoice.Position
import studio.surfaces.card.FuseChoice.Sample

fun main() {
    fun timed(age: Long, duration: Long = 8_000) = Sample(age, maxOf(0, duration - age), duration)
    fun manual(age: Long) = Sample(age, 8_000, 8_000, untimed = true)
    fun sheet(start: Sample = timed(0)) = FuseChoice(listOf("A", "B"), "Pass", Position.SheetTop, start)

    val choice = sheet()
    val first = choice.rows.first()
    check(choice.tap(first, 300, timed(300)) == null)
    check(choice.tap(first, 599, timed(700)) == null)
    check(choice.tap(first, 700, timed(700)) == Choose(0))
    check(choice.rows.isEmpty() && choice.tap(first, 701, timed(701)) == null)
    check(choice.advance(timed(8_000)) == null)
    val edge = sheet()
    check(edge.tap(edge.rows.last(), 600, timed(600)) == Choose(1))

    val idle = sheet()
    check(idle.advance(timed(7_999)) == null)
    val expired = idle.advance(timed(8_000))
    check(expired == Timeout && idle.rows.isEmpty() && idle.advance(timed(9_000)) == null)
    val tie = sheet()
    check(tie.tap(tie.rows.first(), 7_999, timed(8_000)) == Timeout)
    val longer = sheet(timed(0, 24_000))
    check(longer.advance(timed(8_000, 24_000)) == null)
    check(longer.advance(timed(23_999, 24_000)) == null)
    check(longer.advance(timed(24_000, 24_000)) == Timeout)

    val wait = sheet(manual(0))
    val pass = wait.rows.last()
    check(pass.label == "Pass" && wait.tap(pass, 599, manual(599)) == null)
    check(wait.advance(manual(600_000)) == null)
    check(wait.tap(pass, 600_000, manual(600_000)) == expired && wait.rows.isEmpty())

    val restored = sheet()
    val stale = restored.rows.first()
    restored.bind()
    check(restored.tap(stale, 8_000, timed(8_000)) == null)
    val old = restored.rows.first()
    check(restored.tap(old, 700, manual(700)) == null)
    check(restored.rows.size == 3)
    check(restored.tap(restored.rows.first(), 600, manual(600)) == null)
    check(restored.tap(restored.rows.first(), 701, manual(701)) == Choose(0))
    println("P33.13 tap guard, held finger, tie, single exit, extended deadline, manual pass and stale rows")
}
