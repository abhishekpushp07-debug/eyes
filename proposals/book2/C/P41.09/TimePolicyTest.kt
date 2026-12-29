package studio.engine

import studio.engine.director.*
import studio.engine.director.RealtimeRun.*
import studio.engine.director.TimePolicy.*

private enum class Intent { AnswerA, AnswerB, Deadline, MissedCall, DialogTimeout }

private fun standalone() {
    for (expiry in listOf(Intent.Deadline, Intent.MissedCall, Intent.DialogTimeout)) {
        for (policy in TimePolicy.entries) {
            val clock = PlayerCountdown(45_000, policy, expiry)
            val due = if (policy == Extended) 135_000L else 45_000L
            if (policy == Untimed) {
                check(clock.remainingMs == null && clock.canLetPass)
                check(clock.advanceTo(Long.MAX_VALUE) == null)
                check(clock.letPass(Long.MAX_VALUE) === expiry)
            } else {
                check(clock.remainingMs == due && !clock.canLetPass)
                check(clock.letPass(0) == null && clock.advanceTo(due - 1) == null)
                check(clock.remainingMs == 1L && clock.choose(due, Intent.AnswerA) === expiry)
            }
            check(clock.finished && !clock.canLetPass)
            check(clock.letPass(Long.MAX_VALUE) == null && clock.choose(Long.MAX_VALUE, Intent.AnswerA) == null)
        }
    }
    val noSilence = PlayerCountdown(45_000, Untimed, Intent.MissedCall, offersSilence = false)
    check(!noSilence.canLetPass && noSilence.letPass(600_000) == null)
    check(noSilence.setTimePolicy(600_000, Standard) == null)
    check(noSilence.advanceTo(644_999) == null && noSilence.advanceTo(645_000) == Intent.MissedCall)

    val clock = PlayerCountdown(2, Extended, Intent.Deadline)
    check(clock.setTimePolicy(1, Standard) == null && clock.remainingMs == 2L)
    check(clock.setTimePolicy(2, Untimed) == null && clock.advanceTo(102) == null)
    check(clock.setTimePolicy(102, Extended) == null && clock.remainingMs == 2L)
    check(clock.setTimePolicy(104, Untimed) == Intent.Deadline && !clock.canLetPass)
    check(runCatching { clock.advanceTo(103) }.isFailure)
    check(runCatching { PlayerCountdown(Long.MAX_VALUE, Extended, Intent.Deadline) }.isFailure)
    check(runCatching { PlayerCountdown(0, Standard, Intent.Deadline) }.isFailure)
}

private fun evening() {
    val visit = RealtimeRun(60_000, StoryInstant(42), listOf(Cue(9, 20_000)))
    var host = checkNotNull(visit.restore(visit.checkpoint(), 0))
    var now = 0L
    val call = PlayerCountdown(45_000, Standard, Intent.MissedCall)
    var foreground = 0L
    val session = TitleSession { policy, rate ->
        check(host.change(now, rate))
        check(call.setTimePolicy(foreground, policy) == null)
    }
    session.setTimePolicy(Standard)
    check(host.open(0, 7, 45_000))
    now = 10_000
    foreground = now
    session.setTimePolicy(Extended)
    check(call.remainingMs == 105_000L && visit.checkpoint().span.remainingMs == 150_000L)
    val previous = host
    val paused = checkNotNull(previous.pause(40_000))
    check(visit.journal() == listOf(Reveal(9, 40_000, false, false)))
    check(call.advanceTo(paused.activeMs) == null && call.remainingMs == 75_000L)
    now = 1_000
    foreground = paused.activeMs
    host = checkNotNull(visit.restore(paused, now))
    check(visit.restore(paused, now) == null && !previous.change(100_000, Rate.Standard))
    check(visit.history() == listOf(Edit(0, Rate.Standard), Edit(10_000, Rate.Extended)))
    session.setTimePolicy(Untimed)
    now += 600_000
    foreground += 600_000
    check(host.tick(now) && call.advanceTo(foreground) == null)
    check(visit.journal().size == 1 && visit.checkpoint().span.remainingMs == 40_000L)
    check(host.letPass(now) && call.letPass(foreground) === Intent.MissedCall)
    val receipt = visit.journal().last() as Decision
    check(receipt == Decision(7, 640_000, true))
    check(!previous.consume(receipt) && !host.consume(receipt.copy()) && host.consume(receipt))
    check(!host.consume(receipt) && host.letPass(now) && !host.letPass(now))
    check(visit.checkpoint().span.remainingMs == 0L && visit.history().last() == Edit(40_000, Rate.Untimed))
}

private fun worlds(policy: TimePolicy): Set<Int> {
    val outcomes = mapOf(Intent.AnswerA to 14, Intent.AnswerB to 20, Intent.Deadline to 31)
    return outcomes.keys.mapTo(mutableSetOf()) { action ->
        val question = PlayerCountdown(45_000, policy, Intent.Deadline)
        val intent = when {
            action != Intent.Deadline -> question.choose(1_000, action)
            policy == Untimed -> question.letPass(500_000)
            else -> question.advanceTo(500_000)
        }
        outcomes.getValue(checkNotNull(intent))
    }
}

private fun replacement() {
    for (initial in TimePolicy.entries) for (next in TimePolicy.entries) {
        val first = PlayerCountdown(2, initial, Intent.Deadline)
        check(first.advanceTo(1) == null)
        val thirds = 6L - initial.rate.units / 2
        var accept = false
        val slot = object : PlayerCountdown.Handoff {
            var saved: PlayerCountdown.Snapshot? = null
            override fun publish(snapshot: PlayerCountdown.Snapshot): Boolean {
                check(first.choose(99, Intent.AnswerA) == null && !first.handoff(this))
                check(snapshot.remainingThirds == thirds)
                if (accept) saved = snapshot.copy()
                return accept
            }
            override fun claim() = saved.also { saved = null }
        }
        check(!first.handoff(slot) && !first.finished)
        check(first.setTimePolicy(1, Standard) == null && first.remainingMs == (thirds + 2) / 3)
        accept = true
        check(first.handoff(slot) && first.finished && first.advanceTo(99) == null)
        check(first.letPass(0) == null && !first.handoff(slot))
        val clock = checkNotNull(PlayerCountdown.resume(slot, next, Intent.Deadline))
        check(PlayerCountdown.resume(slot, next, Intent.Deadline) == null)
        check(clock.nominalMs == (thirds + 2) / 3)
        if (next == Untimed) {
            check(clock.advanceTo(Long.MAX_VALUE) == null && clock.letPass(Long.MAX_VALUE) === Intent.Deadline)
        } else {
            val due = if (next == Extended) thirds else clock.nominalMs
            check(clock.remainingMs == due && clock.advanceTo(due - 1) == null)
            check(clock.setTimePolicy(due, Untimed) === Intent.Deadline)
        }
        check(clock.nominalMs == 0L && !clock.handoff(slot))
    }
    check(runCatching { PlayerCountdown.Snapshot(1, 4, true) }.isFailure)
    check(runCatching { PlayerCountdown.Snapshot(1, 0, true) }.isFailure)
}

private fun embedded() {
    for (initial in Rate.entries) for (next in TimePolicy.entries) {
        val source = RealtimeRun(60_000, StoryInstant(3_000_000_000), listOf(Cue(5, 2)), initial)
        val first = source.restore(source.checkpoint(), 0)!!
        check(first.open(0, 0, 3, 2))
        val slot = object : Handoff {
            var saved: Snapshot? = null
            override fun publish(snapshot: Snapshot): Boolean {
                saved = snapshot.copy(history = snapshot.history.map { it.copy() })
                return true
            }
            override fun claim() = saved.also { saved = null }
        }
        check(source.handoff(first.pause(1)!!, slot))
        val visit = RealtimeRun.resume(slot)!!
        val host = visit.restore(visit.checkpoint(), 100)!!
        check(host.change(100, next.rate) && !first.passQuestion(100, 0))
        val units = 18L - initial.units
        check(host.fuse(100, 0)!!.remainingUnits == units)
        if (next == Untimed) {
            check(!host.passQuestion(100, 1) && host.passQuestion(600_100, 0))
            check(visit.journal().single() == Decision(0, 600_001, null))
            check(host.letPass(600_100) && visit.journal().last() is Reveal)
        } else {
            val due = 100 + (units + next.rate.units - 1) / next.rate.units
            check(!host.passQuestion(due - 1, 0) && !host.choose(due, 0, 0))
            check(visit.journal().first() is Reveal)
        }
        val receipt = visit.journal().filterIsInstance<Decision>().single()
        check(receipt.timeout && !first.consume(receipt) && host.consume(receipt))
        check(!host.consume(receipt) && !host.passQuestion(600_100, 0))
    }
}

fun main() {
    replacement()
    embedded()
    standalone()
    evening()
    for (policy in TimePolicy.entries) check(worlds(policy) == setOf(14, 20, 31))
    println("9 standalone and 12 director replacements, exact residue, refusal, replay and pass boundaries")
    println("P41.09 synthetic | 4 clocks, 3 policies, 45/135 s, same 3 outcomes, retained evening and receipt passed")
}
