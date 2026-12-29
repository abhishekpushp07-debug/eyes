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

    for (reader in listOf(false, true)) {
        val gate = if (reader) 1_200L else 600L
        val active = sheet()
        val host = active.bind(reader)
        val (a, b) = active.rows
        check(host.down(1, a, timed(gate - 1)) == null)
        check(host.up(1, a, timed(gate)) == null)
        check(host.down(2, a, timed(gate)) == null)
        check(host.up(3, a, timed(gate)) == null)
        check(host.up(2, b, timed(gate)) == null && host.up(2, a, timed(gate)) == null)
        check(host.down(4, b, timed(gate)) == null)
        host.cancel(4)
        check(host.up(4, b, timed(gate)) == null)
        check(host.down(5, b, timed(gate)) == null)
        check(host.up(5, b, timed(gate)) == Choose(1) && host.up(5, b, timed(gate)) == null)
    }

    val retained = sheet()
    val prior = retained.bind()
    val before = retained.rows.first()
    check(prior.down(1, before, timed(700)) == null)
    check(prior.update(timed(900)) == null)
    val current = retained.bind()
    val after = retained.rows.first()
    check(retained.tap(after, 700, timed(1_000)) == null)
    check(prior.up(1, before, timed(8_000)) == null && prior.update(timed(8_000)) == null)
    prior.pause()
    check(current.up(1, after, timed(1_000)) == null)
    check(current.down(2, after, timed(1_000)) == null)
    check(current.update(manual(1_001)) == null)
    check(current.up(2, retained.rows.first(), manual(1_002)) == null)
    val deliberate = retained.rows.last()
    check(current.down(3, deliberate, manual(1_003)) == null)
    check(current.up(3, deliberate, manual(1_004)) == Timeout)

    val last = sheet()
    val finalHost = last.bind()
    val finalRow = last.rows.first()
    check(finalHost.down(1, finalRow, timed(7_999)) == null)
    check(finalHost.up(1, finalRow, timed(8_000)) == Timeout)
    check(finalHost.update(timed(8_000)) == null && last.rows.isEmpty())
    println("P33.13 single exit, deadline tie, pass, replacement, cancel, pointer and 600/1200 ms touch-down")
}
