package studio.ui.phone

import studio.engine.director.*
import studio.engine.director.RealtimeRun.*
import studio.ui.phone.shell.SpanClock
import studio.ui.phone.time.UnhurriedClocks
import studio.ui.phone.time.UnhurriedClocks.*

// Synthetic text and draw projections only. No Android pixels or accessibility tree.
fun main() {
    val ui = UnhurriedClocks(TitleSession { _, _ -> error("unexpected edit") })
    val question = PlayerCountdown(1, TimePolicy.Untimed, "exit")
    val call = PlayerCountdown(1, TimePolicy.Untimed, "miss", offersSilence = false)
    val visit = RealtimeRun(60_000, StoryInstant(61), listOf(Cue(1, 5_000), Cue(2, 15_000)), Rate.Untimed)
    val host = checkNotNull(visit.restore(visit.checkpoint(), 0))
    val span = SpanClock(60, visit.entered, Rate.Untimed, { a, b -> "$a / $b" }) { error("tick") }
    check(host.letPass(0))
    val strip = checkNotNull(ui.strip(question, "01:01", "pass-label"))
    val steps = ui.evening(span, visit, false, 2) { a, b -> "beat $a of $b" } as Steps
    val ring = checkNotNull(ui.incoming(call, "call-label", Controls("accept", null, "reply")))
    check(strip == Strip("01:01", null, "pass-label"))
    check(steps == Steps(1, 2, "beat 1 of 2"))
    check(ring == Incoming("call-label", null, Controls("accept", null, "reply")))
    fun names(view: Surface, next: String? = null) = ui.buttons(view, { true }, next) { error("press") }.map { it.label }
    check(strip.description == "01:01" && names(strip) == listOf("pass-label"))
    check(steps.description == "beat 1 of 2" && names(steps, "next") == listOf("next"))
    check(ring.description == "call-label" && names(ring) == listOf("accept", "reply"))
    span.draw(false) { _, _, _ -> error("unexpected arc") }
    println("P41.10 synthetic | 3/3 Untimed projections, no SHOT evidence")
}
