package studio.engine

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import studio.engine.session.*
import studio.engine.session.StreamProjection.*
import studio.script.compiler.bind.StreamWords
import studio.script.compiler.bind.bindStream
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.Narration
import studio.script.model.AppDef
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.AppId
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*
import studio.script.model.ir.StreamEffect.Cut

fun main() = runBlocking {
    typed()
    val app = AppId("a")
    val beats = mutableListOf("A", "chat \"☆\"", "9 viewers")
    val items = listOf(
        StreamSource(listOf("3 viewers"), title = "T", account = "a", count = IndexedValue(0, 3L)),
        StreamSource(emptyList()),
        StreamSource(beats, count = IndexedValue(2, 9L), reaction = IndexedValue(1, "☆")),
        StreamSource(listOf("B", "C")),
        StreamSource(emptyList()),
        StreamSource(emptyList())
    )
    val stream = StreamDef("s", app, listOf(
        StreamCue(0, Open), StreamCue(0, Count),
        StreamCue(2, Caption), StreamCue(2, Count), StreamCue(2, Reaction),
        StreamCue(3, Caption), StreamCue(4, Effect, Cut), StreamCue(5, End)
    ))
    check(stream.verify(items.size) == null)
    val accessed = mutableListOf<Int>()
    fun selector() = StreamSelector(stream) { index ->
        accessed.add(index)
        items[index]
    }
    val view = selector()
    val open = StreamReveal(0, 1, 12L)
    val other = StreamReveal(1, 0, 13L)
    val first = StreamReveal(2, 1, 18L)
    val last = StreamReveal(3, 2, 20L)
    val cut = StreamReveal(4, 0, 24L)
    val end = StreamReveal(5, 0, 31L)
    fun prefix(vararg events: StreamReveal<Long>) = StreamPrefix(events.toList())
    fun partial(count: Int) = prefix(open, other, first.copy(visibleBeats = count))
    check(view.project(prefix(first, end)) == None && accessed.isEmpty())
    check(view.project(prefix(open.copy(visibleBeats = 0))) == None)
    val base = Live("s", app, "T", "a", 12L, viewers = 3L)
    check(view.project(prefix(open, other)) == base)
    check(accessed == listOf(0, 0))
    val one = base.copy(caption = listOf("A"))
    val two = one.copy(caption = beats.take(2), reactions = "☆")
    val all = two.copy(caption = beats.toList(), viewers = 9L)
    val next = all.copy(caption = listOf("B", "C"), reactions = null)
    val hidden = view.project(partial(1)) as Live
    check(hidden == one && hidden.caption.size == 1)
    check(runCatching { (hidden.caption as MutableList<String>).add("leak") }.isFailure)
    check(view.project(partial(2)) == two)
    check(view.project(partial(3)) == all)
    check(view.project(partial(-1)) == None && view.project(partial(4)) == None)
    val update = StreamPrefix(partial(3).items + last)
    check(view.project(update) == next)
    val effect = StreamPrefix(update.items + cut)
    val finished = StreamPrefix(effect.items + end)
    check(view.project(effect) == next.copy(effect = Cut))
    check(view.project(finished) == Ended("s", 31L))
    check(view.project(update.copy(implicitEnd = 26L)) == Ended("s", 26L))
    check(view.project(prefix(other).copy(implicitEnd = 26L)) == None)
    accessed.clear()
    val leaving = prefix(open, other, first, last).copy(awayItem = other.item)
    check(view.project(leaving.copy(items = listOf(open))) == base)
    check(view.project(leaving) == Ended("s", other.at))
    check(view.project(leaving.copy(implicitEnd = 27L)) == Ended("s", other.at))
    check(view.project(leaving.copy(items = listOf(other, first))) == None)
    check(accessed == listOf(0, 0, 0))
    check(view.project(prefix(open, first, last).copy(awayItem = first.item)) == Ended("s", first.at))
    check(accessed.last() == 0)
    println("P33.08 away on cued and uncued ops, no later reads, episode fallback and unopened path")

    val history = listOf(
        prefix(), prefix(open), prefix(open, other), partial(1), partial(2), partial(2),
        partial(3), update, effect, finished, finished
    )
    val expected = listOf(None, base, one, two, all, next, next.copy(effect = Cut), Ended("s", 31L))
    check(view.states(history.asFlow()).toList() == expected)
    for (point in history.indices) {
        val saved = history[point].items.map { it.copy() }
        val fresh = selector()
        check(fresh.project(StreamPrefix(saved)) == view.project(history[point]))
        check(fresh.states(history.drop(point).asFlow()).toList() == history.drop(point).map(view::project)
            .fold(emptyList<StreamProjection<Long>>()) { acc, v -> if (acc.lastOrNull() == v) acc else acc + v })
    }
    beats[0] = "changed"
    check(hidden == one)
    println("P33.08 synthetic, 11 snapshots, 8 distinct states, 11 prefix restores, hidden beat and mutation checks")
}

private fun typed() {
    val app = AppId("a")
    val apps = listOf(AppDef(app, "stream", "Frame.+"))
    val grammar = EventGrammar(apps)
    val notice = grammar.classify("Frame.+ · T A 8 viewers")
    val source = Narration().read(grammar.classify("X · chat \"☆\" · 0 viewers")).beats
    val ops = mutableListOf<Op>(
        Op.Sys(SysEvent(notice.kind, notice.fields)), Op.Narrate(listOf("B")),
        Op.Narrate(source), Op.Hold(0), Op.Narrate(listOf("C"))
    )
    val words = StreamWords("viewers", "chat")
    val bound = bindStream("s", app, apps, ops, words, 0, setOf(1, 2, 4), mapOf(2 to listOf(Cut)), 3).getOrThrow()
    fun resolve(items: List<Op> = ops, name: IntRange = 0..0) = bound.selector(apps, items, words, name, 2..2)
    val view = checkNotNull(resolve())
    val symbol = grammar.classify("Frame.+ · T 🔹 8 viewers")
    val emoji = listOf(Op.Sys(SysEvent(symbol.kind, symbol.fields))) + ops.drop(1)
    check(bound.selector(apps, emoji, words, 0..0, 2..2) == null)
    check(bound.selector(apps, emoji, words, 0..0, 3..3) == null)
    check(bound.selector(apps, emoji, words, 0..0, 2..3) != null)
    check(resolve(name = -1..1) == null && resolve(name = 1..1) == null && resolve(name = 0..99) == null)
    check(resolve(ops.take(2) + Op.Hold(0) + ops.drop(3)) == null)
    check(resolve(ops.take(2) + Op.Narrate(listOf("X")) + ops.drop(3)) == null)
    check(resolve(ops.drop(1) + ops.first()) == null)
    check(bound.selector(listOf(apps.single().copy(label = "Other")), ops, words, 0..0, 2..2) == null)
    ops.clear()
    val open = StreamReveal(0, 1, 1)
    val earlier = StreamReveal(1, 1, 2)
    fun state(n: Int, scene: Boolean = false, vararg rest: StreamReveal<Int>) = view.project(
        StreamPrefix(listOf(open, earlier, StreamReveal(2, n, 3, scene)) + rest)
    )
    val live = Live("s", app, "T", "A", 1, 8L, listOf("B"))
    check(state(0) == live)
    check(state(1) == live.copy(caption = listOf("X"), effect = Cut))
    check(state(2) == live.copy(caption = source.take(2), reactions = "☆", effect = Cut))
    check(state(3) == live.copy(caption = source, reactions = "☆", viewers = 0L, effect = Cut))
    check(state(3, true) == live.copy(caption = emptyList(), effect = Cut))
    val alternate = StreamReveal(4, 1, 5)
    check(state(3, false, StreamReveal(3, 0, 4), alternate) == Ended("s", 4))
    check(state(3, false, alternate) == live.copy(caption = listOf("C"), viewers = 0L, effect = Cut))
    println("P33.08 typed notice, 9 source rejections, 4 beat boundaries, scene suppression, 2 paths")
}
