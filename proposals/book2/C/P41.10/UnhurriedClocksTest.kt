package studio.ui.phone

import java.io.IOException
import java.nio.file.Files
import studio.platform.settings.*
import studio.engine.director.*
import studio.engine.director.RealtimeRun.*
import studio.engine.director.TimePolicy.*
import studio.ui.phone.shell.SpanClock
import studio.ui.phone.time.UnhurriedClocks
import studio.ui.phone.time.UnhurriedClocks.*

private fun frozen() {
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
    fun evening() = ui.evening(span, visit, true, 3) { a, b ->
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

private fun settingsAndActions() {
    val folder = Files.createTempDirectory("clock-settings")
    try {
        val file = folder.resolve("preferences")
        var store = SettingsV2(file)
        val settings = Settings(
            { TimePolicy.valueOf(store.get(ClockTiming).name) },
            { store.set(ClockTiming, ClockChoice.valueOf(it.name)) }
        )
        val question = PlayerCountdown(45_000, Standard, "expired")
        val call = PlayerCountdown(18_000, Standard, "missed")
        val visit = RealtimeRun(60_000, StoryInstant(61), listOf(Cue(1, 12_000)))
        val host = visit.restore(visit.checkpoint(), 0)!!
        val clock = SpanClock(60, visit.entered, Rate.Standard, { a, b -> "$a/$b" }) { error("tick") }
        var now = 0L
        val session = TitleSession { policy, rate ->
            check(host.change(now, rate))
            check(question.setTimePolicy(now, policy) == null && call.setTimePolicy(now, policy) == null)
        }
        val ui = UnhurriedClocks(session, settings)
        ui.restore()
        now = 10_000
        ui.shade(Untimed)
        check(host.open(now, 0, 5_000))
        now += 600_000
        val controls = Controls("A", "D", "M")
        val incoming = ui.incoming(call, "caller", controls, "P")!!
        val stale = ui.buttons(incoming, { true }) { error("retired policy") }
        check(stale.map { it.label } == listOf("A", "D", "M", "P"))
        check(host.fuse(now, 0)!!.remainingUnits == 30_000L)
        ui.shade(Extended)
        check(call.remainingMs == 24_000L && question.remainingMs == 105_000L)
        ui.shade(Untimed)
        check(stale.none { it.press() })
        store = SettingsV2(file) { if (it == 1) throw IOException("interrupt") }
        check(runCatching { ui.shade(Standard) }.exceptionOrNull() is IOException)
        check(call.remainingMs == null && question.canLetPass)
        store = SettingsV2(file)
        check(store.get(ClockTiming) == ClockChoice.Untimed)
        val restored = UnhurriedClocks(session, settings)
        restored.restore()
        val strip = restored.strip(host.fuse(now, 0), "01:01", "P")!!
        val pass = restored.buttons(strip, { true }) { it == Action.Pass && host.passQuestion(now, 0) }.single()
        check(pass.label == "P" && pass.press() && !pass.press())
        check((visit.journal().single() as Decision).timeout)
        check(restored.strip(host.fuse(now, 0), "01:01", "P") == null)
        fun steps() = restored.evening(clock, visit, true, 1) { a, b -> "$a/$b" } as Steps
        check(steps().completed == 0)
        val next = restored.buttons(steps(), { steps().completed == 0 }, "Next") {
            it == Action.Step && host.letPass(now)
        }.single()
        check(next.press() && !next.press() && steps().completed == 1)
        val fresh = restored.incoming(call, "caller", controls, "P")!!
        for (bad in listOf(Controls("", "D", null), Controls("D", " d ", null))) {
            check(runCatching { restored.buttons(fresh.copy(controls = bad), { true }) { true } }.isFailure)
        }
        lateinit var live: List<Button>
        live = restored.buttons(fresh, { !call.finished }) {
            check(!live.first().press())
            it == Action.Pass && call.letPass(now) == "missed"
        }
        check(live.last().press() && live.none { it.press() })
        check(restored.evening(clock, visit, false, 1) { _, _ ->
            restored.shade(Standard)
            "stale"
        } == null)
        check(question.remainingMs == 35_000L)
    } finally {
        folder.toFile().deleteRecursively()
    }
}

fun main() {
    frozen()
    settingsAndActions()
    println("P41.10 synthetic | save, reopen, interrupted write, strip, beat, call, duplicate and stale controls")
}
