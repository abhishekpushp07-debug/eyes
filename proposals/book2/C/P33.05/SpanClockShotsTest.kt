package studio.ui.phone

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Rate
import studio.engine.director.StoryInstant
import studio.ui.phone.shell.SpanClock

// Synthetic draw commands only. Production screenshots and accessibility tree checks remain open.
fun main() {
    val visit = RealtimeRun(120_000, StoryInstant(62), emptyList())
    val host = checkNotNull(visit.restore(visit.checkpoint(), 0))
    val clock = SpanClock(60, visit.entered, Rate.Standard, { now, end -> "$now / $end" }) {}
    fun frame(at: Long, reduced: Boolean = false): String {
        check(host.tick(at))
        val state = visit.checkpoint()
        clock.sample(state.span, state.rate, false)
        val label = checkNotNull(clock.label)
        var arc = "none"
        clock.draw(reduced) { start, sweep, stroke -> arc = "$start $sweep $stroke" }
        return "${label.description} ${label.alertEnd} $arc"
    }
    check(frame(30_000) == "01:00 / 01:02 true -90.0 180.0 1.0")
    check(frame(85_000) == "01:01 / 01:02 true -90.0 150.0 1.0")
    check(frame(85_000, true) == "01:01 / 01:02 true -90.0 120.0 1.0")
    check(host.change(85_000, Rate.Untimed))
    check(frame(85_000) == "01:01 / 01:02 false none")
    println("P33.05 4/4 synthetic draw commands, no SHOT evidence")
}
