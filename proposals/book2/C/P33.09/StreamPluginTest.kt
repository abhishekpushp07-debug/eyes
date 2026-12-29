package studio.apps.stream

import studio.apps.stream.page.Stage
import studio.apps.stream.page.StreamPage.Idle
import studio.apps.stream.page.StreamPage.Live
import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.*
import studio.engine.director.StoryInstant
import studio.engine.session.*
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.script.model.AppId
import studio.script.compiler.bind.StreamClose
import studio.script.compiler.bind.StreamStep
import studio.script.compiler.bind.StreamWords
import studio.script.compiler.bind.bindStream
import studio.script.compiler.bind.report
import studio.script.compiler.sem.EventGrammar
import studio.script.model.AppDef
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.StreamEffect.*
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*

fun main() {
    pathBoundaries()
    restoredVisit()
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

private fun pathBoundaries() {
    val app = AppId("a")
    val apps = listOf(AppDef(app, "stream", "F"))
    val event = EventGrammar(apps).classify("F · T A")
    val ops = listOf(
        Op.Sys(SysEvent(event.kind, event.fields)), Op.Narrate(listOf("X")),
        Op.Say(ContactId("c"), Body.Text("6 viewers")), Op.Scene(PlaceId("p"), emptyList()),
        Op.Scene(PlaceId("q"), listOf("B", "chat \"☆\"", "0 viewers", "C")), Op.Narrate(listOf("Y"))
    )
    val words = StreamWords("viewers", "chat")
    val bound = bindStream("s", app, apps, ops, words, 0, setOf(1, 5),
        mapOf(2 to listOf(LightsDown), 4 to listOf(WhiteOut)), 4).getOrThrow()
    val selector = checkNotNull(bound.selector(apps, ops, words, 0..0, 2..2))
    fun route(close: StreamClose?, vararg items: Int): StreamVisit {
        val schedule = items.map { Cue(it, minOf(it + 1L, 4L)) }
        val path = bound.report(schedule.map { StreamStep(it.item, it.dueMs, away = it.item == 3) })
        check(path?.close == close)
        val away = path?.takeIf { it.close == StreamClose.Away }?.at?.item
        return StreamVisit(selector, RealtimeRun(60_000, StoryInstant(1), schedule), away)
    }
    val slot = object : Handoff {
        private var stored: Snapshot? = null
        override fun publish(snapshot: Snapshot): Boolean {
            check(stored == null)
            stored = snapshot
            return true
        }
        override fun claim() = stored.also { stored = null }
    }
    val plugin = StreamPlugin(app, "F", "i", "A", "*", "-", Stage.Still("img"))
    val explicit = route(StreamClose.Explicit, 0, 1, 2, 3, 4)
    fun page() = plugin.page(app, explicit.current(), explicit.opening) as Live
    val first = checkNotNull(explicit.attach(0))
    check(first.tick(3) && explicit.reveal(first, 1, 1))
    check(page().narration == listOf("X") && page().viewers == null && page().effect == null)
    check(!explicit.reveal(first, 2, 2) && explicit.reveal(first, 2, 1))
    check(page().viewers == 6L && page().effect == LightsDown)
    check(first.change(3, Rate.DoubleTime) && explicit.pause(first, 4))
    val second = checkNotNull(explicit.attach(600_004))
    check(second.change(600_004, Rate.Extended) && second.tick(600_005))
    check(!explicit.reveal(second, 4, 1) && second.tick(600_006))
    check(!explicit.reveal(second, 3, 1) && explicit.reveal(second, 4, 1))
    val saved = page()
    check(saved.narration == listOf("X") && saved.viewers == 6L && saved.edgeReaction == null)
    check(saved.effect == WhiteOut && explicit.replace(slot))
    val owner = checkNotNull(explicit.attach(20))
    check(page() == saved && !explicit.finishEpisode(second, 600_007) && !explicit.reveal(second, 4, 2))
    check(!explicit.reveal(owner, 4, 2, inScene = true) && explicit.reveal(owner, 4, 2))
    check(page().edgeReaction == "☆" && page().viewers == 6L && page().narration == listOf("X"))
    check(!explicit.reveal(owner, 4, 1) && explicit.reveal(owner, 4, 3) && page().viewers == 0L)
    check(!explicit.reveal(owner, 4, 5) && explicit.reveal(owner, 4, 4))
    check(explicit.state() == StreamProjection.Ended("s", 6L) && explicit.current() == null)

    val away = route(StreamClose.Away, 0, 1, 2, 3, 5)
    val a = checkNotNull(away.attach(0))
    check(a.change(3, Rate.Untimed) && away.reveal(a, 1, 1) && away.current() != null)
    check(a.letPass(5) && !away.reveal(a, 5, 1) && away.state() == StreamProjection.Ended("s", 5L))
    check(away.replace(slot))
    val b = checkNotNull(away.attach(0))
    check(away.finishEpisode(b, 7) && away.state() == StreamProjection.Ended("s", 5L))
    check(plugin.page(app, away.current(), away.opening) == Idle("A", "-"))

    val episode = route(StreamClose.Episode, 0, 1, 2)
    val active = checkNotNull(episode.attach(0))
    check(episode.pause(active, 3) && !episode.finishEpisode(active, 30) && episode.current() != null)
    val resumed = checkNotNull(episode.attach(600_003))
    check(!episode.finishEpisode(resumed, 1) && episode.finishEpisode(resumed, 600_009))
    check(episode.state() == StreamProjection.Ended("s", 9L))
    check(episode.attach(0) == null && !episode.replace(slot) && !episode.finishEpisode(resumed, 600_010))
    val absent = route(null, 1, 3, 5)
    check(absent.finishEpisode(checkNotNull(absent.attach(0)), 5) && absent.state() == StreamProjection.None)
    println("P33.09 typed Say and Scene, 4 path reports, ends at 6/5/9 active ms or absent, grouped untimed return")
}

private fun restoredVisit() {
    val app = AppId("a")
    val apps = listOf(AppDef(app, "stream", "F"))
    val event = EventGrammar(apps).classify("F · T A")
    val ops = listOf(Op.Sys(SysEvent(event.kind, event.fields)),
        Op.Narrate(listOf("X", "chat \"☆\"", "0 viewers")), Op.Hold(0))
    val words = StreamWords("viewers", "chat")
    val bound = bindStream("s", app, apps, ops, words, 0, setOf(1), emptyMap(), 2).getOrThrow()
    val selector = checkNotNull(bound.selector(apps, ops, words, 0..0, 2..2))
    fun fresh() = StreamVisit(selector, RealtimeRun(60_000, StoryInstant(1),
        listOf(Cue(0, 1), Cue(1, 2), Cue(2, 4)), Rate.Extended))
    val plugin = StreamPlugin(app, "F", "i", "A", "*", "-", Stage.Still("img"))
    val visit = fresh()
    val notice = visit.opening
    fun page() = plugin.page(app, visit.current(), notice) as Live
    val first = checkNotNull(visit.attach(0))
    check(!visit.reveal(first, 1, 1))
    check(first.change(4, Rate.DoubleTime) && visit.pause(first, 5))
    val second = checkNotNull(visit.attach(600_005))
    check(page().narration.isEmpty() && !first.tick(600_005))
    check(second.change(600_005, Rate.Extended) && second.tick(600_006))
    check(visit.reveal(second, 1, 1))
    val hidden = page()
    check(hidden.narration == listOf("X") && hidden.edgeReaction == null && hidden.viewers == null)
    val slot = object : Handoff {
        var state: Snapshot? = null
        override fun publish(snapshot: Snapshot): Boolean {
            check(snapshot.progressUnits == 13L && snapshot.activeMs == 6L)
            check(snapshot.history == listOf(Edit(0, Rate.Extended), Edit(4, Rate.DoubleTime), Edit(5, Rate.Extended)))
            state = snapshot.copy()
            return true
        }
        override fun claim() = state.also { state = null }
    }
    check(visit.replace(slot) && slot.claim() == null && !second.tick(600_007))
    val owner = checkNotNull(visit.attach(50))
    check(page() == hidden && !visit.reveal(second, 1, 2))
    check(!visit.reveal(owner, 1, 4) && !visit.reveal(owner, 1, 0) && page() == hidden)
    check(visit.reveal(owner, 1, 2) && page().edgeReaction == "☆" && page().viewers == null)
    check(visit.reveal(owner, 1, 3) && page().viewers == 0L)
    check(owner.tick(55) && page().viewers == 0L)
    check(owner.tick(56) && visit.current() == null)
    check(visit.close(owner, 56) && visit.attach(57) == null)
    val other = fresh()
    val next = checkNotNull(other.attach(200))
    check(next.tick(206) && other.reveal(next, 1, 3, inScene = true))
    check(plugin.page(app, other.current(), notice) == Idle("A", "-"))
    check(plugin.page(app, other.current(), other.opening) == hidden.copy(narration = emptyList()))
    val last = bindStream("s", app, apps, ops, words, 0, setOf(1), emptyMap(), 1).getOrThrow()
    val terminal = StreamVisit(checkNotNull(last.selector(apps, ops, words, 0..0, 2..2)),
        RealtimeRun(60_000, StoryInstant(1), listOf(Cue(0, 1), Cue(1, 2))))
    val finalHost = checkNotNull(terminal.attach(0))
    check(finalHost.tick(2) && terminal.reveal(finalHost, 1, 2) && terminal.current() != null)
    check(!terminal.reveal(finalHost, 1, 4) && terminal.reveal(finalHost, 1, 3) && terminal.current() == null)
    check(!terminal.reveal(finalHost, 1, 3))
    println("P33.09 typed stream, 600 s pause, two edits, replacement at 13 sixths, stale host and path rejected")
}
