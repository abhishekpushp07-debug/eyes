package studio.apps.stream

import kotlin.math.abs
import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Rate
import studio.engine.director.StoryInstant
import studio.render.fx.safety.FlashPolicy
import studio.render.fx.stream.StreamEffects.Cue

private class StageSlot : RealtimeRun.Handoff {
    private var data: RealtimeRun.Snapshot? = null
    override fun publish(snapshot: RealtimeRun.Snapshot): Boolean {
        data = snapshot.copy(events = snapshot.events.map { (it as RealtimeRun.Reveal).copy() })
        return true
    }
    override fun claim() = data.also { data = null }
}

private fun returning(rate: Rate, restricted: Boolean, late: Boolean) {
    val visit = StreamDirector(RealtimeRun(60000, StoryInstant(1),
        listOf(RealtimeRun.Cue(4, 100), RealtimeRun.Cue(3, 300), RealtimeRun.Cue(2, 1000))))
    val seen = mutableListOf<Int>()
    val stage = StreamStage(visit::sample, visit::reveals) {
        seen.add(it)
        when (it) {
            4 -> listOf(Cue.LightsDown)
            3 -> listOf(Cue.WhiteOut)
            else -> listOf(Cue.Cut, Cue.WhiteOut)
        }
    }
    val first = checkNotNull(visit.attach(0))
    val page = checkNotNull(stage.attach(first) { FlashPolicy(restricted) })
    checkNotNull(page.frame(checkNotNull(visit.sample(first))))
    check(first.change(100, rate))
    val delay = if (rate == Rate.Untimed) 500L else 1200L / rate.units
    if (rate == Rate.Untimed) check(first.letPass(100 + delay))
    if (!late) {
        check(first.tick(100 + delay))
        checkNotNull(page.frame(checkNotNull(visit.sample(first))))
    }
    check(first.tick(200 + delay))
    val old = checkNotNull(visit.sample(first))
    check(visit.pause(first, 200 + delay) && visit.replace(null, StageSlot()))
    check(page.frame(old) == null)
    val second = checkNotNull(visit.attach(900000))
    val miniature = checkNotNull(stage.attach(second) { FlashPolicy(restricted) })
    val now = checkNotNull(visit.sample(second))
    check(miniature.frame(old) == null && page.frame(now) == null && now.rate == rate)
    val frame = checkNotNull(miniature.frame(now))
    val dim = (1.0 - delay * 0.0009) * if (restricted) 0.5 else 1.0
    val expected = if (restricted) dim * 0.9 + 0.05 else minOf(0.8, dim) * 0.6 + 0.32
    check(abs(frame.channel(1.0) - expected) < 1e-12 && frame.freezeField == restricted)
    val returned = checkNotNull(stage.attach(second) { FlashPolicy(restricted) })
    miniature.detach()
    check(miniature.frame(now) == null && checkNotNull(returned.frame(now)).channel(1.0) == frame.channel(1.0))
    check(second.change(900000, Rate.Untimed) && second.letPass(900000))
    val ended = checkNotNull(returned.frame(checkNotNull(visit.sample(second))))
    check(ended.mark("L", "E") == "E" && ended.channel(1.0) == 0.0 && seen == listOf(4, 3, 2))
}

fun main() {
    for (rate in Rate.entries) for (restricted in listOf(false, true)) for (late in listOf(false, true)) {
        returning(rate, restricted, late)
    }
    val visit = StreamDirector(RealtimeRun(60000, StoryInstant(1), listOf(RealtimeRun.Cue(0, 1))))
    val owner = checkNotNull(visit.attach(0))
    var stale = true
    val stage = StreamStage(visit::sample, visit::reveals) {
        if (stale) {
            check(owner.tick(1))
            listOf(Cue.Cut)
        } else listOf(Cue.WhiteOut)
    }
    val view = checkNotNull(stage.attach(owner) { FlashPolicy(false) })
    check(owner.tick(1) && view.frame(checkNotNull(visit.sample(owner))) == null)
    stale = false
    check(!checkNotNull(view.frame(checkNotNull(visit.sample(owner)))).ended)
    println("P33.11 16 page/miniature returns across rates, restrictions and draw delays, stale binding rejected")
}
