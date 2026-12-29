package studio.render.fx.safety

import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.RealtimeRun
import studio.engine.director.StoryInstant
import studio.platform.a11y.ComfortPort
import studio.platform.a11y.ComfortSnapshot
import studio.platform.settings.ClockChoice
import studio.platform.settings.ClockTiming
import studio.platform.settings.Follow
import studio.platform.settings.ReduceMotion
import studio.platform.settings.SettingsV2
import studio.render.fx.safety.StageDelivery.Event
import studio.render.fx.stream.StreamEffects.Cue

private fun director() = RealtimeRun(60_000, StoryInstant(100),
    listOf(RealtimeRun.Cue(4, 100), RealtimeRun.Cue(8, 500)))

private fun resumed(file: Path, phone: ComfortPort, input: MutableStateFlow<ComfortSnapshot>) {
    val flags = listOf(null, false, true)
    var cases = 0
    for (motion in Follow.entries) {
        SettingsV2(file).set(ReduceMotion, motion)
        val saved = Files.readAllBytes(file)
        for (system in flags) for (override in flags) {
            input.value = ComfortSnapshot(animationsOff = system)
            val restored = SettingsV2(file)
            val run = director()
            val delivery = StageDelivery(run)
            val first = checkNotNull(run.restore(run.checkpoint(), 900))
            val view = checkNotNull(delivery.attach(first, restored, phone) { override })
            val safe = motion == Follow.On || (motion == Follow.System && system == true) || override == true
            val start = checkNotNull(view.frame(run.checkpoint()))
            check(start.freezeField == safe && start.channel(1.0) == if (safe) 0.5 else 1.0)
            check(first.tick(1000))
            val reveal = run.journal().single() as RealtimeRun.Reveal
            val white = Event(0, Cue.WhiteOut, reveal)
            val entry = checkNotNull(view.frame(run.checkpoint(), white))
            check(entry.freezeField == safe && entry.channel(1.0) == if (safe) 0.5 else 0.8)
            check(first.tick(1200))
            val before = checkNotNull(view.frame(run.checkpoint()))
            val paused = checkNotNull(first.pause(1200))
            check(view.frame(paused) == null)
            val second = checkNotNull(run.restore(paused, 0))
            val replacement = checkNotNull(delivery.attach(second, SettingsV2(file), phone) { override })
            check(delivery.attach(first, restored, phone) == null)
            check(view.frame(run.checkpoint(), Event(1, Cue.Cut, reveal)) == null)
            view.detach()
            val after = checkNotNull(replacement.frame(run.checkpoint(), Event(0, Cue.WhiteOut, reveal)))
            check(after.channel(0.0) == before.channel(0.0) && after.channel(1.0) == before.channel(1.0))
            check(second.tick(200))
            val advanced = checkNotNull(replacement.frame(run.checkpoint()))
            check(abs(advanced.channel(0.0) - if (safe) 0.2 else 0.68) < 1e-10)
            check(restored.changes.value == 0L && restored.get(ClockTiming) == ClockChoice.Untimed)
            check(saved.contentEquals(Files.readAllBytes(file)))
            cases++
        }
    }
    println("StageDelivery: $cases restored motion, phone and flash choices, pause and host changes, no writes")
}

private fun transitions(file: Path, phone: ComfortPort, input: MutableStateFlow<ComfortSnapshot>) {
    val store = SettingsV2(file)
    store.set(ReduceMotion, Follow.System)
    input.value = ComfortSnapshot()
    val run = director()
    val owner = checkNotNull(run.restore(run.checkpoint(), 0))
    val delivery = StageDelivery(run)
    var change: (() -> Unit)? = null
    val a = checkNotNull(delivery.attach(owner, store, phone) { change?.invoke(); null })
    check(checkNotNull(a.frame(run.checkpoint())).freezeField.not())
    input.value = ComfortSnapshot(animationsOff = true)
    check(checkNotNull(a.frame(run.checkpoint())).freezeField)
    input.value = ComfortSnapshot(animationsOff = false)
    check(owner.tick(100))
    val reveal = run.journal().first() as RealtimeRun.Reveal
    val cut = Event(0, Cue.Cut, reveal)
    val white = Event(0, Cue.WhiteOut, reveal)
    check(a.frame(run.checkpoint(), Event(0, Cue.Cut, reveal.copy())) == null)
    check(a.frame(run.checkpoint(), Event(1, Cue.Cut, reveal)) == null)
    val stale = run.checkpoint()
    check(owner.tick(100) && a.frame(stale, cut) == null)
    lateinit var b: StageDelivery.Host
    change = {
        check(a.frame(run.checkpoint(), cut) == null)
        b = checkNotNull(delivery.attach(owner, store, phone))
    }
    check(a.frame(run.checkpoint(), cut) == null)
    check(a.frame(run.checkpoint(), white) == null)
    val first = checkNotNull(b.frame(run.checkpoint(), white))
    check(first.channel(1.0) == 0.8 && !first.freezeField)
    check(owner.tick(300))
    check(checkNotNull(b.frame(run.checkpoint())).channel(1.0) == 0.8)
    store.set(ReduceMotion, Follow.On)
    val clamped = checkNotNull(b.frame(run.checkpoint()))
    check(clamped.freezeField && clamped.channel(1.0) == 0.5)
    store.set(ReduceMotion, Follow.Off)
    val c = checkNotNull(delivery.attach(owner, SettingsV2(file), phone))
    check(owner.tick(800))
    val end = Event(1, Cue.Cut, run.journal().last() as RealtimeRun.Reveal)
    check(b.frame(run.checkpoint(), end) == null && c.frame(run.checkpoint(), cut) == null)
    val fading = checkNotNull(c.frame(run.checkpoint()))
    check(fading.freezeField && abs(fading.channel(1.0) - 0.25) < 1e-10)
    check(owner.tick(1300))
    check(checkNotNull(c.frame(run.checkpoint())).channel(1.0) == 0.0)
    check(checkNotNull(c.frame(run.checkpoint(), end)).mark("live", "ended") == "ended")
    check(c.frame(run.checkpoint(), Event(2, Cue.WhiteOut, end.reveal)) == null)
    c.detach()
    check(c.frame(run.checkpoint()) == null)
    println("StageDelivery: stale and nested cuts rejected, live clamp and 1s fade retained, terminal mark")
}

fun main() {
    val file = Files.createTempFile("stage", ".txt")
    val scope = CoroutineScope(Dispatchers.Unconfined)
    try {
        Files.writeString(file, "schema=2\nclockTiming=Untimed\n")
        val input = MutableStateFlow(ComfortSnapshot())
        val phone = ComfortPort(scope, input)
        resumed(file, phone, input)
        transitions(file, phone, input)
    } finally {
        scope.cancel()
        Files.deleteIfExists(file)
    }
}
