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

fun main() {
    standalone()
    evening()
    for (policy in TimePolicy.entries) check(worlds(policy) == setOf(14, 20, 31))
    println("P41.09 synthetic | 4 clocks, 3 policies, 45/135 s, same 3 outcomes, retained evening and receipt passed")
}
