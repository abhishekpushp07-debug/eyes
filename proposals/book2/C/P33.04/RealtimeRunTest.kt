package studio.engine

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.*
import studio.engine.director.SpanState
import studio.engine.director.StoryInstant

private val end = StoryInstant(2)
private val pair = listOf(Cue(1, 60_000), Cue(2, 120_000))
private fun run(rate: Rate = Rate.Standard, cues: List<Cue> = pair) = RealtimeRun(120_000, end, cues, rate)
private fun RealtimeRun.attach(nowMs: Long = 0) = checkNotNull(restore(checkpoint(), nowMs))
private fun RealtimeRun.decision() = journal().filterIsInstance<Decision>().single()

private fun pauseHurryAndCuts() {
    val visit = run()
    check(visit.entered == SpanState(120_000, 120_000, end))
    val first = visit.attach()
    check(first.play(0, 60_001, 60_000))
    first.hurry()
    val paused = checkNotNull(first.pause(30_000))
    check(paused.span.remainingMs == 90_000L)
    check(!first.tick(630_000) && visit.checkpoint() === paused)
    val back = checkNotNull(visit.restore(paused, 630_000))
    back.hurry()
    check(back.tick(659_999) && visit.journal().isEmpty())
    check(back.tick(660_000) && visit.journal() == listOf(Reveal(1, 60_000, true, false)))
    check(back.play(660_000, 70_000, 60_001))
    check(back.tick(719_999) && visit.journal().size == 1)
    check(back.tick(720_000) && visit.journal().last() == Reveal(2, 120_000, true, true))
    check(back.tick(Long.MAX_VALUE) && visit.checkpoint().activeMs == 120_000L)
    check(visit.checkpoint().span.remainingMs == 0L && visit.journal().size == 2)
}

private fun allowanceAndInheritedDeadline() {
    val visit = run(Rate.DoubleTime)
    val host = visit.attach()
    check(visit.entered.totalMs == 240_000L && host.open(0, 7))
    check(host.tick(119_999) && visit.journal().isEmpty())
    check(host.tick(120_000) && visit.journal().single() == Reveal(1, 120_000, false, false))
    check(host.tick(239_999) && visit.checkpoint().span.remainingMs == 1L)
    check(!host.choose(240_000, 7))
    check(visit.journal().takeLast(2) == listOf(Reveal(2, 240_000, false, false), Decision(7, 240_000, true)))
}

private fun editedHistoryWinsAcrossOwners() {
    val visit = run()
    val first = visit.attach()
    check(first.open(0, 17, 18_000))
    val stale = visit.checkpoint()
    check(first.change(17_996, Rate.Extended))
    check(first.change(17_999, Rate.Standard))
    check(visit.restore(stale, 0) == null)
    val paused = checkNotNull(first.pause(18_000))
    check(paused.activeMs == 18_000L && visit.journal().isEmpty())

    val other = run()
    val wrong = other.attach()
    check(wrong.open(0, 17, 18_000) && wrong.tick(18_000))
    val early = other.decision()
    check(early == Decision(17, 18_000, true))
    check(visit.restore(other.checkpoint(), 0) == null)
    val second = checkNotNull(visit.restore(paused, 700_000))
    check(!second.consume(early) && !first.tick(18_002))
    check(second.tick(700_001) && visit.journal().isEmpty())
    val third = visit.attach(5)
    check(!second.change(700_002, Rate.Untimed))
    check(third.tick(6) && visit.decision() == Decision(17, 18_002, true))
    check(visit.history() == listOf(Edit(0, Rate.Standard), Edit(17_996, Rate.Extended), Edit(17_999, Rate.Standard)))
    val due = visit.decision()
    val fourth = visit.attach()
    check(!third.consume(due) && !fourth.consume(early) && !fourth.consume(due.copy()))
    check(fourth.consume(due) && !fourth.consume(due) && !visit.attach().consume(due))
}

private fun originalDeadlineSurvivesEditedClaim() {
    val visit = run()
    val first = visit.attach()
    check(first.open(0, 17, 18_000))
    val paused = checkNotNull(first.pause(17_999))
    val conflict = run()
    val edited = conflict.attach()
    check(edited.open(0, 17, 18_000))
    check(edited.change(17_996, Rate.Extended) && edited.change(17_999, Rate.Standard))
    check(edited.tick(18_002))
    val late = conflict.decision()
    check(late == Decision(17, 18_002, true))
    val second = checkNotNull(visit.restore(paused, 100))
    check(!second.consume(late) && second.tick(101))
    val due = visit.decision()
    check(due == Decision(17, 18_000, true))
    val third = visit.attach()
    check(!third.consume(late) && !second.consume(due) && third.consume(due))
    check(!third.consume(late) && !visit.attach().consume(late))
    check(visit.journal() == listOf(due))
}

private fun fractionalRemainderAndLateWake() {
    val visit = run()
    val host = visit.attach()
    check(host.open(0, 5, 18_000))
    check(host.change(17_998, Rate.Extended) && host.change(17_999, Rate.Standard))
    check(host.change(18_000, Rate.Extended))
    val next = visit.attach()
    check(next.tick(1) && visit.journal().isEmpty())
    check(next.tick(Long.MAX_VALUE) && visit.decision() == Decision(5, 18_002, true))
}

private fun deliberateActionsAndTies() {
    val visit = run(Rate.Untimed, listOf(Cue(9, 60_000)) + pair)
    val host = visit.attach()
    check(host.open(0, 3, 60_000) && host.play(0, 500, 500))
    check(host.tick(400_000) && visit.journal().isEmpty())
    check(visit.checkpoint().span == visit.entered && host.letPass(400_000))
    check(visit.journal() == listOf(
        Reveal(9, 400_000, false, false), Reveal(1, 400_000, false, false), Decision(3, 400_000, true)
    ))
    check(host.tick(500_000) && visit.journal().size == 3)
    check(host.letPass(500_000) && visit.journal().last() == Reveal(2, 500_000, false, false))
    check(!host.letPass(500_000))
}

private fun staleSelectionsAndReversedSamples() {
    val visit = run()
    val token = visit.checkpoint()
    val first = checkNotNull(visit.restore(token, 50))
    check(visit.current(first) && !visit.current(first, token))
    check(visit.restore(token, 50) == null)
    val previous = visit.checkpoint()
    check(visit.current(first, previous) && previous === visit.checkpoint())
    val second = visit.attach(50)
    check(!visit.current(first) && !visit.current(second, previous))
    val now = visit.checkpoint()
    check(visit.current(second, now) && !visit.current(first, now) && now.span == previous.span)
    check(!first.tick(51) && !second.tick(49) && first.pause(50) == null)
    check(second.open(50, 6, 1_000) && second.choose(1_049, 6))
    check(!visit.current(second, now))
    check(!second.open(1_049, 6) && second.tick(2_000))
    check(visit.journal() == listOf(Decision(6, 999, false)))
    val frozen = checkNotNull(second.pause(2_000))
    check(!visit.current(second) && !visit.current(second, frozen))
}

private fun retainedPromptAndOption() {
    val visit = run()
    val first = visit.attach()
    check(first.change(116_000, Rate.Extended))
    check(!first.open(116_000, 9, 8_000, 0) && first.open(116_000, 9, 8_000, 2))
    check(first.prompt(116_000, 9) == Prompt(0, 12_000, 12_000, false))
    val paused = checkNotNull(first.pause(117_500))
    val back = checkNotNull(visit.restore(paused, 10))
    check(first.prompt(117_501, 9) == null && !first.choose(117_501, 9, null))
    check(back.change(10, Rate.Standard))
    check(back.prompt(10, 9) == Prompt(1_500, 12_000, 3_500, false))
    check(!back.choose(10, 9, -1) && !back.choose(10, 9, 2))
    check(back.choose(3_509, 9, 1) && !back.choose(3_509, 9, null))
    check(visit.decision() == Decision(9, 120_999, 1))
    check(back.prompt(3_510, 9) == null && visit.journal().last() == Reveal(2, 121_000, false, false))
}

private fun clippedFuseAcrossRates() {
    val visit = run(Rate.DoubleTime)
    val owner = visit.attach()
    check(owner.open(239_999, 3, 8_000))
    check(owner.fuse(239_999, 3) == Fuse(Prompt(0, 1, 1, false), 3, 3))
    check(owner.change(239_999, Rate.Extended))
    check(owner.fuse(239_999, 3) == Fuse(Prompt(0, 1, 2, false), 3, 3))
    val saved = checkNotNull(owner.pause(240_000))
    val back = checkNotNull(visit.restore(saved, 0))
    check(owner.fuse(240_001, 3) == null)
    check(back.fuse(0, 3) == Fuse(Prompt(1, 1, 1, false), 1, 3))
    check(back.change(0, Rate.Untimed))
    check(back.fuse(1_200, 3) == Fuse(Prompt(1_201, 1, 1, true), 1, 3))
    check(back.change(1_200, Rate.Standard))
    check(back.fuse(1_201, 3) == null && !back.choose(1_201, 3))
    check(visit.journal().takeLast(2) == listOf(Reveal(2, 241_201, false, false), Decision(3, 241_201, null)))
}

private fun replaySyntheticWorld() {
    data class World(val visible: List<Int> = emptyList(), val answers: Map<Int, Boolean> = emptyMap())
    fun World.apply(event: Event) = when (event) {
        is Reveal -> copy(visible = visible + event.item)
        is Decision -> copy(answers = answers + (event.item to event.timeout))
    }

    val visit = run()
    val host = visit.attach()
    check(host.open(0, 7, 75_000))
    var live = World()
    var cursor = 0
    for (at in listOf(60_000L, 75_000L, 120_000L)) {
        check(host.tick(at))
        live = live.apply(visit.journal()[cursor++])
    }
    val replay = visit.journal().fold(World()) { world, event -> world.apply(event) }
    check(live == World(listOf(1, 2), mapOf(7 to true)))
    check(live == replay && live.hashCode() == replay.hashCode())
    val batched = run()
    val other = batched.attach()
    check(other.open(0, 7, 75_000) && other.tick(200_000))
    check(batched.journal() == visit.journal())
}

private class Slot : Handoff {
    private var saved: Snapshot? = null
    private var used = false

    @Synchronized override fun publish(snapshot: Snapshot): Boolean {
        if (used) return false
        used = true
        saved = snapshot.copy(history = snapshot.history.map { it.copy() }, cues = snapshot.cues.map { it.copy() })
        return true
    }

    @Synchronized override fun claim() = saved.also { saved = null }
}

private fun replaceBetweenRateEdits() {
    val until = StoryInstant(4_294_967_298L)
    for (rate in listOf(Rate.Extended, Rate.DoubleTime)) {
        val visit = RealtimeRun(60_000, until, listOf(Cue(1, 1)), rate)
        val first = visit.attach()
        val stale = visit.checkpoint()
        check(first.open(0, 9, 1, 2) && first.play(0, 3, 4) && first.change(1, Rate.Standard))
        val token = checkNotNull(first.pause(1))
        val slot = Slot()
        check(token.span == SpanState(60_001, 60_000, until))
        check(!visit.handoff(stale, slot) && visit.handoff(token, slot))
        check(!visit.handoff(token, Slot()) && visit.restore(token, 2) == null)
        val back = checkNotNull(RealtimeRun.resume(slot))
        check(RealtimeRun.resume(slot) == null && back.entered == visit.entered)
        check(back.history() == visit.history() && back.checkpoint().span == token.span)
        val host = back.attach(600_001)
        check(host.change(600_001, Rate.DoubleTime))
        val left = if (rate == Rate.Extended) 2L else 1L
        val fuse = checkNotNull(host.fuse(600_001, 9))
        check(fuse == Fuse(Prompt(1, 6 / rate.units, left, false), 6 - rate.units, 6))
        check(host.tick(600_000 + left) && back.journal().isEmpty())
        check(!host.choose(600_001 + left, 9, 1))
        check(back.journal() == listOf(Reveal(1, 1 + left, left < 2, true), Decision(9, 1 + left, null)))
    }
}

private fun replacementReceiptsAndManualProgress() {
    val visit = run(Rate.Untimed)
    val host = visit.attach()
    check(host.open(0, 1) && host.choose(1, 1) && host.consume(visit.decision()))
    check(host.letPass(2) && host.open(2, 2, 5, 2) && host.choose(3, 2, 1))
    val old = visit.journal().last() as Decision
    val slot = Slot()
    check(visit.handoff(visit.checkpoint(), slot))
    check(!host.consume(old) && !host.tick(4))
    val back = checkNotNull(RealtimeRun.resume(slot))
    val next = back.attach()
    check(!back.handoff(back.checkpoint(), slot))
    check(!next.consume(old) && !next.consume(back.journal().first() as Decision))
    val owed = back.journal().last() as Decision
    check(owed.option == 1 && next.consume(owed) && !next.consume(owed))
    check(!next.open(0, 1) && !next.open(0, 2))
    check(next.open(0, 3) && next.letPass(5))
    check(back.journal() == visit.journal() + listOf(Reveal(2, 8, false, false), Decision(3, 8, null)))
    check(back.checkpoint().span == SpanState(120_000, 0, end))
}

private fun fractionalTiedMark() {
    val cues = listOf(Cue(9, 70_000), Cue(2, 70_000))
    for (left in 1L..5L) for (rate in listOf(Rate.Standard, Rate.DoubleTime, Rate.Extended)) {
        val visit = run(cues = cues)
        val first = visit.attach()
        check(first.open(69_000, 4, 1_000, 2))
        // Spend part of the last 12 sixths at each rate, leaving exactly 1..5 sixths.
        val halves = left % 2
        val thirds = (12 - left - halves * 3) / 2
        val at = 69_998 + halves + thirds
        check(first.change(69_998, Rate.DoubleTime) && first.change(69_998 + halves, Rate.Extended))
        check(first.change(at, Rate.Untimed))
        val slot = Slot()
        check(visit.handoff(checkNotNull(first.pause(at)), slot))
        val back = checkNotNull(RealtimeRun.resume(slot))
        val host = back.attach(600_000)
        check(host.change(600_000, rate))
        val delay = (left + rate.units - 1) / rate.units
        val prompt = Prompt(at - 69_000, 1_000, delay, false)
        check(host.fuse(600_000, 4) == Fuse(prompt, left, 6_000))
        check(host.play(600_000, delay + 1, delay))
        check(host.tick(600_000 + delay - 1) && back.journal().isEmpty())
        check(!host.choose(600_000 + delay, 4, 1))
        val due = at + delay
        val expected = listOf(Reveal(9, due, true, false), Reveal(2, due, false, false), Decision(4, due, null))
        check(back.journal() == expected)
        val receipt = back.decision()
        check(host.consume(receipt) && !host.consume(receipt))
        val used = Slot()
        check(back.handoff(back.checkpoint(), used))
        val last = checkNotNull(RealtimeRun.resume(used))
        val fresh = last.attach()
        check(!fresh.consume(receipt) && !fresh.consume(last.decision()))
        check(!fresh.open(0, 4) && fresh.tick(Long.MAX_VALUE) && last.journal() == expected)
    }
}

fun main() {
    val cases = listOf(::pauseHurryAndCuts, ::allowanceAndInheritedDeadline, ::editedHistoryWinsAcrossOwners,
        ::originalDeadlineSurvivesEditedClaim, ::fractionalRemainderAndLateWake, ::deliberateActionsAndTies, ::staleSelectionsAndReversedSamples,
        ::retainedPromptAndOption, ::clippedFuseAcrossRates, ::replaySyntheticWorld,
        ::replaceBetweenRateEdits, ::replacementReceiptsAndManualProgress, ::fractionalTiedMark)
    for (test in cases) {
        test()
        println("PASS ${test.name}")
    }
    println("P33.04 ${cases.size}/${cases.size}")
}
