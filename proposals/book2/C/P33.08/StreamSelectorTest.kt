package studio.engine

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import studio.engine.session.*
import studio.engine.session.StreamProjection.*
import studio.script.model.AppId
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*
import studio.script.model.ir.StreamEffect.Cut

fun main() = runBlocking {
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
