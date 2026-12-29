package studio.render.fx.safety

import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import studio.apps.stream.StreamDirector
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

private class Slot : RealtimeRun.Handoff {
    private var state: RealtimeRun.Snapshot? = null
    private var published = false

    override fun publish(snapshot: RealtimeRun.Snapshot): Boolean {
        if (published) return false
        published = true
        state = snapshot.copy(events = snapshot.events.map {
            when (it) {
                is RealtimeRun.Reveal -> it.copy()
                is RealtimeRun.Decision -> it.copy()
            }
        })
        return true
    }

    override fun claim() = state.also { state = null }
}

private fun resumed(file: Path, phone: ComfortPort, input: MutableStateFlow<ComfortSnapshot>, transfer: Boolean) {
    val flags = listOf(null, false, true)
    var cases = 0
    for (motion in Follow.entries) {
        SettingsV2(file).set(ReduceMotion, motion)
        val saved = Files.readAllBytes(file)
        for (system in flags) for (override in flags) {
            input.value = ComfortSnapshot(animationsOff = system)
            val restored = SettingsV2(file)
            val run = director()
            val visit = StreamDirector(run)
            val delivery = if (transfer) StageDelivery(visit::sample, visit::reveals) else StageDelivery(run)
            val first = checkNotNull(visit.attach(900))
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
            check(visit.pause(first, 1200))
            val paused = run.checkpoint()
            check(view.frame(paused) == null)
            if (transfer) {
                val slot = Slot()
                check(visit.replace(null, slot) && slot.claim() == null)
            }
            val second = checkNotNull(visit.attach(0))
            val reopened = SettingsV2(file)
            val replacement = checkNotNull(delivery.attach(second, reopened, phone) { override })
            check(delivery.attach(first, restored, phone) == null)
            val latest = checkNotNull(visit.sample(second))
            val fresh = visit.reveals().single()
            check(latest.activeMs == 300L && fresh == reveal && (fresh !== reveal) == transfer)
            check(view.frame(latest, Event(1, Cue.Cut, fresh)) == null)
            view.detach()
            check(replacement.frame(paused) == null)
            if (transfer) check(replacement.frame(latest, white) == null)
            check(replacement.frame(latest, Event(0, Cue.WhiteOut, fresh.copy())) == null)
            val after = checkNotNull(replacement.frame(latest, Event(0, Cue.WhiteOut, fresh)))
            check(after.channel(0.0) == before.channel(0.0) && after.channel(1.0) == before.channel(1.0))
            check(second.tick(200))
            val advanced = checkNotNull(replacement.frame(checkNotNull(visit.sample(second))))
            check(abs(advanced.channel(0.0) - if (safe) 0.2 else 0.68) < 1e-10)
            check(reopened.changes.value == 0L && reopened.get(ClockTiming) == ClockChoice.Untimed)
            check(saved.contentEquals(Files.readAllBytes(file)))
            cases++
        }
    }
    println("StageDelivery: $cases pause/restore, transfer=$transfer, reopened settings, no writes")
}

private fun activeTransfer(file: Path, phone: ComfortPort) {
    val settings = SettingsV2(file)
    settings.set(ReduceMotion, Follow.Off)
    val run = RealtimeRun(60_000, StoryInstant(1), listOf(RealtimeRun.Cue(2, 10), RealtimeRun.Cue(1, 10)))
    val visit = StreamDirector(run)
    val delivery = StageDelivery(visit::sample, visit::reveals)
    val owner = checkNotNull(visit.attach(0))
    val slot = Slot()
    var transfer = false
    val view = checkNotNull(delivery.attach(owner, settings, phone) {
        if (transfer) check(visit.replace(owner, slot))
        null
    })
    check(owner.tick(210))
    val sample = checkNotNull(visit.sample(owner))
    val last = visit.reveals().last()
    val white = Event(0, Cue.WhiteOut, last)
    check(checkNotNull(view.frame(sample, white)).channel(1.0) == 0.8)
    settings.set(ReduceMotion, Follow.On)
    val clamp = checkNotNull(view.frame(sample))
    check(clamp.freezeField && clamp.channel(1.0) == 0.5)
    check(owner.tick(410))
    val before = checkNotNull(visit.sample(owner))
    transfer = true
    check(view.frame(before, Event(1, Cue.Cut, last)) == null)
    settings.set(ReduceMotion, Follow.Off)
    val bytes = Files.readAllBytes(file)
    val next = checkNotNull(visit.attach(9000))
    val restored = checkNotNull(delivery.attach(next, SettingsV2(file), phone))
    val now = checkNotNull(visit.sample(next))
    val (older, current) = visit.reveals()
    check(now.activeMs == 410L && !visit.replace(next, slot))
    check(restored.frame(now, Event(1, Cue.Cut, older)) == null)
    check(restored.frame(now, Event(0, Cue.LightsDown, current)) == null)
    check(restored.frame(now, Event(1, Cue.Cut, last)) == null)
    val fade = checkNotNull(restored.frame(now))
    check(fade.freezeField && abs(fade.channel(1.0) - 0.4) < 1e-10)
    check(next.tick(9800))
    val end = checkNotNull(visit.sample(next))
    check(checkNotNull(restored.frame(end)).channel(1.0) == 0.0)
    check(checkNotNull(restored.frame(end, Event(1, Cue.Cut, current))).mark("live", "ended") == "ended")
    check(bytes.contentEquals(Files.readAllBytes(file)))
    println("StageDelivery: active transfer during policy read, refused republish, ordered ties and retained fade")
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
        resumed(file, phone, input, transfer = false)
        resumed(file, phone, input, transfer = true)
        transitions(file, phone, input)
        activeTransfer(file, phone)
    } finally {
        scope.cancel()
        Files.deleteIfExists(file)
    }
}
