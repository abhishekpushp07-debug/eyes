package studio.ui.phone

import studio.engine.director.*
import studio.engine.director.RealtimeRun.*
import studio.engine.director.TimePolicy.*
import studio.ui.phone.shell.SpanClock
import studio.ui.phone.time.UnhurriedClocks
import studio.ui.phone.time.UnhurriedClocks.*

fun main() {
    var now = 0L
    val question = PlayerCountdown(10_000, Standard, "timeout")
    val call = PlayerCountdown(10_000, Standard, "miss", offersSilence = false)
    val visit = RealtimeRun(60_000, StoryInstant(61), listOf(Cue(1, 20_000), Cue(2, 20_000), Cue(3, 40_000)))
    val host = checkNotNull(visit.restore(visit.checkpoint(), now))
    val span = SpanClock(60, visit.entered, Rate.Standard, { a, b -> "$a / $b" }) { error("unexpected tick") }
    val ui = UnhurriedClocks(TitleSession { policy, rate ->
        check(host.change(now, rate))
        check(question.setTimePolicy(now, policy) == null && call.setTimePolicy(now, policy) == null)
    })
    fun strip() = ui.strip(question, "01:01", "pass-label")
    fun ring() = ui.incoming(call, "call-label", Controls("accept", "reject", null))
    fun evening() = ui.evening(span, visit.checkpoint(), true, visit.journal().count { it is Reveal }, 3) { a, b ->
        "$a / $b"
    }
    now = 2_000
    ui.shade(Standard)
    check(strip() == Strip("01:01", 8_000, null) && ring()?.pulseMs == 8_000L && evening() is Ring)
    ui.shade(Untimed)
    val frozen = listOf(strip(), ring(), evening())
    check(frozen == listOf(Strip("01:01", null, "pass-label"),
        Incoming("call-label", null, Controls("accept", "reject", null)), Steps(0, 3, "0 / 3")))
    repeat(8_001) {
        now++
        check(host.tick(now) && question.advanceTo(now) == null && call.advanceTo(now) == null)
        check(listOf(strip(), ring(), evening()) == frozen)
        span.draw(false) { _, _, _ -> error("unexpected arc") }
    }
    ui.shade(Extended)
    check(strip() == Strip("01:01", 24_000, null) && ring()?.pulseMs == 24_000L && evening() is Ring)
    now += 3_000
    ui.shade(Standard)
    check(strip()?.hairlineMs == 7_000L && ring()?.pulseMs == 7_000L)
    ui.shade(Untimed)
    check(host.letPass(now) && evening() == Steps(2, 3, "2 / 3"))
    check(host.letPass(now) && evening() == Steps(3, 3, "3 / 3"))
    check(host.letPass(now) && evening() == null)
    check(question.letPass(now) == "timeout" && question.letPass(now) == null && strip() == null)
    check(call.choose(now, "reject") == "reject" && call.choose(now, "accept") == null && ring() == null)
    val noPass = PlayerCountdown(1, Untimed, "exit", offersSilence = false)
    check(ui.strip(noPass, "01:01", "") == Strip("01:01", null, null))
    check(noPass.choose(Long.MAX_VALUE, "accept") == "accept")
    println("P41.10 synthetic JVM | 3 surfaces, 8001 frozen samples, 8s to 24s, 2 cue groups, one silence")
}
