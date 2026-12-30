package studio.ui.phone

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.*
import studio.engine.director.StoryInstant
import studio.ui.phone.shell.SpanClock

private class Visit(val rate: Rate = Rate.Standard, capMs: Long = 120_000) {
    val run = RealtimeRun(capMs, StoryInstant(1441), listOf(Cue(1, (capMs + 1) / 2), Cue(2, capMs)), rate)
    var host = checkNotNull(run.restore(run.checkpoint(), 0))
    val ticks = mutableListOf<Long>()
    val clock = SpanClock(1439, run.entered, rate, { now, end -> "Time $now, ends at $end" }) {
        ticks.add(run.checkpoint().activeMs)
    }

    fun show(at: Long, haptics: Boolean = true) {
        check(host.tick(at))
        val state = run.checkpoint()
        clock.sample(state.span, state.rate, haptics)
    }

    fun sweep(reduceMotion: Boolean = false): Float? {
        var angle: Float? = null
        clock.draw(reduceMotion) { start, sweep, width ->
            check(start == -90f && width == 1f && angle == null)
            angle = sweep
        }
        return angle
    }
}

private fun minuteAndMarks() {
    val visit = Visit()
    with(visit) {
        val first = checkNotNull(clock.label)
        check(first.description == "Time 23:59, ends at 00:01" && first.alertEnd)
        val steps = mutableSetOf<Float?>()
        for (at in 0L until 60_000) {
            show(at)
            check(clock.label === first)
            steps.add(sweep(true))
        }
        check(steps == setOf(0f, 60f, 120f, 180f, 240f, 300f) && ticks.isEmpty())
        show(60_000)
        val second = checkNotNull(clock.label)
        check(second !== first && second.time == "00:00" && sweep() == 0f)
        for (at in 60_001L until 120_000) {
            show(at)
            check(clock.label === second)
        }
        check(ticks == listOf(70_000L, 80_000L, 90_000L, 100_000L, 110_000L,
            115_000L, 116_000L, 117_000L, 118_000L, 119_000L))
        show(120_000)
        check(clock.label == null && sweep() == null)
    }
}

private fun pauseReturnAndRateHistory() {
    with(Visit()) {
        show(30_000)
        check(sweep() == 180f)
        check(host.change(30_000, Rate.DoubleTime))
        show(30_000)
        check(sweep() == 180f)
        val first = host
        val saved = checkNotNull(first.pause(50_000))
        clock.sample(saved.span, saved.rate, true)
        check(sweep() == 240f)
        host = checkNotNull(run.restore(saved, 650_000))
        check(!first.tick(700_000))
        show(650_000)
        check(sweep() == 240f && ticks.isEmpty())
        check(host.change(650_000, Rate.Extended))
        show(709_999)
        check(clock.label?.time == "23:59" && run.journal().isEmpty())
        show(710_000)
        check(clock.label?.time == "00:00" && run.journal() == listOf(Reveal(1, 110_000, false, false)))
        show(740_000)
        show(740_000)
        check(ticks == listOf(140_000L))
        check(run.history() == listOf(Edit(0, Rate.Standard), Edit(30_000, Rate.DoubleTime), Edit(50_000, Rate.Extended)))
    }
}

private fun manualAndMuted() {
    with(Visit(Rate.Untimed)) {
        show(800_000)
        check(sweep() == null && clock.label?.alertEnd == false && clock.label?.end == "00:01")
        check(host.letPass(800_000))
        show(800_000)
        check(clock.label?.time == "00:00")
        check(host.change(800_000, Rate.Standard))
        show(800_000)
        check(sweep() == 0f)
        for (at in 800_001L..859_999) show(at, false)
        show(859_999)
        check(ticks.isEmpty())
        clock.sample(null, Rate.Standard, true)
        check(clock.label == null && sweep() == null)
    }
}

private fun fractionalTurn() {
    with(Visit(Rate.DoubleTime, 60_001)) {
        check(host.change(1, Rate.Extended))
        show(90_002)
        check(clock.label?.time == "23:59" && run.journal().isEmpty())
        show(90_003)
        check(clock.label?.time == "00:00" && run.journal().size == 1)
    }
}

private fun longEpochAcrossMidnight() {
    val midnight = 1_440L * 3_000_000
    val visit = RealtimeRun(120_000, StoryInstant(midnight + 1), emptyList())
    val host = checkNotNull(visit.restore(visit.checkpoint(), 0))
    val clock = SpanClock(midnight - 1, visit.entered, Rate.Standard, { a, b -> "$a / $b" }) {}
    check(clock.label?.description == "23:59 / 00:01")
    check(host.tick(60_000))
    val sample = visit.checkpoint()
    clock.sample(sample.span, sample.rate, false)
    check(clock.label?.description == "00:00 / 00:01")
}

private fun selectedSamples() {
    for (pause in listOf(false, true)) for (rate in Rate.entries) {
        val visit = Visit()
        val run = visit.run
        val old = visit.host
        var ticks = 0
        val slot = SpanClock(1439, run, { time, end -> "$time / $end" }) { ticks++ }
        check(old.change(60_000, rate))
        val before = run.checkpoint()
        check(slot.sample(old, before, true))
        val saved = if (pause) checkNotNull(old.pause(60_000)) else before
        val now = if (pause) 960_000L else 60_000L
        val fresh = checkNotNull(run.restore(saved, now))
        val current = run.checkpoint()
        val label = checkNotNull(slot.label)
        check(!slot.sample(old, current, true) && !slot.sample(fresh, saved, true))
        slot.sample(null, Rate.Standard, true)
        check(slot.sample(fresh, current, true) && slot.label === label && label.alertEnd == (rate != Rate.Untimed))
        check(fresh.change(now, Rate.DoubleTime))
        check(!slot.sample(fresh, current, true) && slot.sample(fresh, run.checkpoint(), true))
        check(fresh.tick(now + 20_000))
        val mark = run.checkpoint()
        check(mark.activeMs == 80_000L && slot.sample(fresh, mark, true))
        check(slot.sample(fresh, mark, true) && ticks == 1)
        check(run.history().last() == Edit(60_000, Rate.DoubleTime))
        check(fresh.tick(now + 120_000))
        check(!slot.sample(old, run.checkpoint(), true) && slot.label != null)
        check(slot.sample(fresh, run.checkpoint(), true) && slot.label == null)
    }
}

private fun interruptedDescription() {
    for (mode in listOf("pause", "replace", "resample")) {
        val run = RealtimeRun(120_000, StoryInstant(2), emptyList())
        val first = checkNotNull(run.restore(run.checkpoint(), 0))
        var ticks = 0
        var interrupted = false
        lateinit var clock: SpanClock
        clock = SpanClock(0, run, { time, _ ->
            if (time == "00:01" && !interrupted) {
                interrupted = true
                if (mode == "resample") {
                    check(clock.sample(first, run.checkpoint(), false))
                } else {
                    val saved = checkNotNull(first.pause(70_000))
                    if (mode == "replace") {
                        val next = checkNotNull(run.restore(saved, 670_000))
                        check(next.change(670_000, Rate.Untimed))
                        check(clock.sample(next, run.checkpoint(), true))
                    }
                }
                "Withdrawn"
            } else time
        }) { ticks++ }
        val original = checkNotNull(clock.label)
        check(first.tick(70_000))
        val mark = run.checkpoint()
        check(!clock.sample(first, mark, true) && interrupted && ticks == 0)
        var arc: Float? = null
        clock.draw(false) { _, angle, _ -> arc = angle }
        when (mode) {
            "pause" -> {
                check(clock.label === original && arc == 0f)
                val next = checkNotNull(run.restore(run.checkpoint(), 670_000))
                check(next.tick(680_000) && clock.sample(next, run.checkpoint(), true))
                check(clock.label?.description == "00:01" && ticks == 1)
            }
            "replace" -> check(clock.label == SpanClock.Label("00:01", "00:02", false, "00:01") && arc == null)
            "resample" -> {
                check(clock.label?.description == "00:01" && arc == 60f)
                check(clock.sample(first, mark, true) && ticks == 0)
            }
        }
    }
}

private class Transfer : Handoff {
    private var state: Snapshot? = null
    override fun publish(snapshot: Snapshot): Boolean {
        state = snapshot
        return true
    }
    override fun claim() = state.also { state = null }
}

private val marks = listOf(50, 40, 30, 20, 10, 5, 4, 3, 2, 1)

private fun rebuildAtMarks() {
    for (pause in listOf(false, true)) for (rate in Rate.entries) {
        var run = RealtimeRun(120_000, StoryInstant(1441), emptyList(), Rate.DoubleTime)
        var host = checkNotNull(run.restore(run.checkpoint(), 0))
        var ticks = 0
        fun bind() = SpanClock(1439, run, { now, end -> "$now / $end" }) { ticks++ }
        var clock = bind()
        var now = 60_000L
        var remaining = 90
        for ((index, mark) in marks.withIndex()) {
            check(host.change(now, Rate.Extended) && clock.sample(host, run.checkpoint(), true))
            now += (remaining - mark) * 3_000L
            remaining = mark
            check(host.tick(now) && clock.sample(host, run.checkpoint(), true) && ticks == index + 1)
            check(host.change(now, rate) && clock.sample(host, run.checkpoint(), true))
            val label = checkNotNull(clock.label)
            val saved = if (pause) checkNotNull(host.pause(now)) else run.checkpoint()
            val history = run.history()
            val slot = Transfer()
            check(run.handoff(saved, slot) && !clock.sample(host, saved, true))
            run = checkNotNull(RealtimeRun.resume(slot))
            check(run.history() == history && run.checkpoint().span == saved.span)
            clock = bind()
            val restored = clock.label
            now += 600_000
            host = checkNotNull(run.restore(run.checkpoint(), now))
            check(!clock.sample(host, saved, true) && clock.sample(host, run.checkpoint(), true))
            check(ticks == index + 1) { "Repeated $mark-second tick, paused=$pause, rate=$rate" }
            check(restored == label && clock.label === restored)
        }
    }
}

private fun skipUntimedMark() {
    for ((skip, live) in marks.zipWithNext()) for (pause in listOf(false, true)) {
        for (rate in listOf(Rate.Standard, Rate.DoubleTime, Rate.Extended)) {
            val due = (120 - skip) * 1_000L
            val at = 2 * due - 1 // Half a nominal millisecond before the skipped mark.
            val visit = RealtimeRun(120_000, StoryInstant(1441), listOf(Cue(1, due)), Rate.DoubleTime)
            val old = checkNotNull(visit.restore(visit.checkpoint(), 0))
            var ticks = 0
            fun bind(run: RealtimeRun) = SpanClock(1439, run, { a, b -> "$a / $b" }) { ticks++ }
            val first = bind(visit)
            check(old.tick(at) && first.sample(old, visit.checkpoint(), false))
            check(old.change(at, Rate.Untimed) && first.sample(old, visit.checkpoint(), true))
            check(old.letPass(at) && first.sample(old, visit.checkpoint(), true))
            check(first.label?.alertEnd == false && ticks == 0)
            val saved = if (pause) checkNotNull(old.pause(at)) else visit.checkpoint()
            val slot = Transfer()
            check(visit.handoff(saved, slot))
            val back = checkNotNull(RealtimeRun.resume(slot))
            val clock = bind(back)
            val now = at + 600_000
            val fresh = checkNotNull(back.restore(back.checkpoint(), now))
            check(clock.sample(fresh, back.checkpoint(), true) && clock.label == first.label)
            check(fresh.change(now, rate) && clock.sample(fresh, back.checkpoint(), true))
            check(clock.label?.alertEnd == true && ticks == 0)
            check(!old.change(now, Rate.Standard) && !old.tick(now) && visit.restore(saved, now) == null)
            check(!first.sample(old, saved, true) && !clock.sample(old, back.checkpoint(), true))
            check(!clock.sample(fresh, saved, true) && RealtimeRun.resume(slot) == null)
            val next = now + (skip - live) * 1_000L * Rate.Standard.units / rate.units
            check(fresh.tick(next - 1) && clock.sample(fresh, back.checkpoint(), true) && ticks == 0)
            check(fresh.tick(next) && clock.sample(fresh, back.checkpoint(), true) && ticks == 1)
            check(clock.sample(fresh, back.checkpoint(), true) && ticks == 1)
            check(back.history() == listOf(Edit(0, Rate.DoubleTime), Edit(at, Rate.Untimed), Edit(at, rate)))
            check(back.journal() == listOf(Reveal(1, at, false, false)))
        }
    }
}

fun main() {
    minuteAndMarks()
    pauseReturnAndRateHistory()
    manualAndMuted()
    fractionalTurn()
    longEpochAcrossMidnight()
    selectedSamples()
    interruptedDescription()
    rebuildAtMarks()
    skipUntimedMark()
    println("P33.05 9/9, 3 interrupted descriptions, 8 switches, 80 mark rebuilds, 54 untimed skips, 6 steps, 10 ticks")
}
