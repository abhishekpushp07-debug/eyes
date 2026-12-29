package studio.apps.stream

import studio.apps.stream.page.Stage
import studio.apps.stream.page.StreamPage.Idle
import studio.apps.stream.page.StreamPage.Live
import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.*
import studio.engine.director.StoryInstant
import studio.engine.session.*
import studio.script.model.AppId
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*

fun main() {
    val app = AppId("a")
    val other = AppId("b")
    val notice = Opening(app, "s")
    val plugin = StreamPlugin(app, "label", "icon", "A", "L", "I", Stage.Still("img"))
    val idle = Idle("A", "I")
    check(plugin.kind == "stream" && plugin.label == "label" && plugin.iconKey == "icon")
    check(plugin.page(other, null) == null && plugin.page(app, null) == idle)
    val selector = StreamSelector(StreamDef("s", app, listOf(
        StreamCue(0, Open), StreamCue(1, Caption), StreamCue(1, Reaction), StreamCue(1, Count), StreamCue(2, End)
    ))) { i ->
        when (i) {
            0 -> StreamSource(listOf("N"), "T", "A")
            1 -> StreamSource(listOf("X", "Y", "Z"), count = IndexedValue(2, 0L), reaction = IndexedValue(1, "+"))
            else -> StreamSource(emptyList())
        }
    }
    val run = RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 3), Cue(2, 6)))
    fun snapshot(beats: Int): OnAir<AppId>? {
        val reveals = run.journal().filterIsInstance<Reveal>().map {
            StreamReveal(it.item, when (it.item) { 0 -> 1; 1 -> beats; else -> 0 }, it.activeMs)
        }
        val live = selector.project(StreamPrefix(reveals)) as? StreamProjection.Live ?: return null
        return OnAir(notice, live.app, live.id, live.title, live.account, live.viewers,
            live.caption, live.reactions, live.effect)
    }
    fun page(beats: Int) = plugin.page(app, snapshot(beats), notice)
    check(page(0) == idle)
    val first = checkNotNull(run.restore(run.checkpoint(), 0))
    check(first.change(1, Rate.DoubleTime))
    check((page(0) as Live).narration.isEmpty())
    val saved = checkNotNull(first.pause(5))
    val before = page(1) as Live
    check(before.narration == listOf("X") && before.edgeReaction == null && before.viewers == null)
    val next = checkNotNull(run.restore(saved, 600_005))
    check(!first.tick(600_010) && page(1) == before)
    check(next.change(600_005, Rate.Extended))
    check(run.history() == listOf(Edit(0, Rate.Standard), Edit(1, Rate.DoubleTime), Edit(5, Rate.Extended)))
    val two = page(2) as Live
    check(two.narration == listOf("X", "Y") && two.edgeReaction == "+" && two.viewers == null)
    val all = checkNotNull(snapshot(3))
    check((page(3) as Live).viewers == 0L && page(4) == idle)
    check(plugin.page(app, all.copy(opening = Opening(app, "s")), notice) == idle)
    check(plugin.page(app, all.copy(id = "s2"), notice) == idle)
    check(plugin.page(app, all.copy(app = other), notice) == idle)
    check(plugin.page(app, all.copy(account = "B"), notice) == idle)
    check(plugin.page(app, all, Opening(other, "s")) == null)
    check(plugin.page(app, all.copy(viewers = -1L)) == idle)
    val mutable = mutableListOf("M")
    val captured = plugin.page(app, all.copy(caption = mutable)) as Live
    mutable.clear()
    check(captured.narration == listOf("M"))
    check(runCatching { (captured.narration as MutableList<String>).clear() }.isFailure)
    check(next.tick(600_013) && page(3) is Live)
    check(next.tick(600_014) && page(3) == idle)
    println("P33.09 synthetic notice, three beat boundaries, stale routes, two rate edits and paused return")
}
