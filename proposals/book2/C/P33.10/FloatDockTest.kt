package studio.ui.phone

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Handoff
import studio.engine.director.RealtimeRun.Snapshot
import studio.engine.director.StoryInstant
import studio.ui.phone.shell.FloatDock
import studio.ui.phone.shell.FloatDock.*
import studio.ui.phone.shell.FloatingStream
import studio.ui.phone.shell.FloatingStream.*

private fun restoredDock() {
    val layer = FloatingStream(IntSize(320, 560), IntSize(100, 80), IntSize(24, 24), 48)
    val opening = Opening()
    val phone = Shell(Live(opening, "F", "L", listOf("A")))
    val first = checkNotNull(layer.attach(opening))
    check(layer.bind(phone, first))
    val old = checkNotNull(layer.target)
    layer.drag(old, Offset(0, 480))
    layer.release(old)
    layer.drag(old, Offset(180, 140))
    check(layer.pause(first) && layer.target == null && !layer.bind(phone, first))

    val second = checkNotNull(layer.attach(opening))
    check(layer.bind(phone, second))
    val window = checkNotNull(layer.target)
    check(window.translation == Offset(0, 480) && layer.activate(old) == null)
    layer.swipeOff(window)
    val tab = checkNotNull(layer.target)
    check(tab.surface == Surface.Tab && tab.translation == Offset(0, 512))
    val third = checkNotNull(layer.attach(opening))
    val tray = phone.copy(occupied = listOf(IntRect(0, 480, 320, 560)))
    check(layer.bind(tray, third) && !layer.pause(second) && !layer.bind(phone, second))
    val moved = checkNotNull(layer.target)
    check(moved.surface == Surface.Tab && moved.translation == Offset(0, 0))
    check(layer.activate(tab) == null && layer.target === moved)
    check(layer.activate(moved) == null && layer.target?.translation == Offset(0, 0))
    layer.swipeOff(checkNotNull(layer.target))
    val other = Opening()
    val next = checkNotNull(layer.attach(other))
    check(!layer.bind(phone, next) && !layer.bind(phone) && layer.target == null)
    val fresh = Shell(Live(other, "F", "L", emptyList()))
    check(layer.bind(fresh, next) && layer.target?.surface == Surface.Window)
    val target = checkNotNull(layer.target)
    check(target.content.newest == null && layer.activate(target) === other)
    check(!layer.bind(Shell(null), third) && layer.target === target)
    check(layer.bind(Shell(null), next) && !layer.bind(fresh, next) && layer.target == null)
    println("P33.10 restored dock, interrupted drag, moved tab, same-key successor and terminal close")
}

private fun selectedDock() {
    for (pause in listOf(false, true)) for (rate in RealtimeRun.Rate.entries) {
        val run = RealtimeRun(120_000, StoryInstant(2), emptyList())
        val old = checkNotNull(run.restore(run.checkpoint(), 0))
        val layer = FloatingStream(IntSize(320, 560), IntSize(100, 80), IntSize(24, 24), 48, run)
        val opening = Opening()
        val phone = Shell(Live(opening, "F", "L", listOf("A")))
        check(!layer.bind(phone) && layer.attach(opening) == null)
        val first = checkNotNull(layer.attach(opening, old))
        check(layer.bind(phone, first) && old.change(30_000, rate))
        val previous = checkNotNull(layer.target)
        layer.drag(previous, Offset(10, 80))
        val saved = if (pause) checkNotNull(old.pause(40_000)) else {
            check(old.tick(40_000))
            run.checkpoint()
        }
        val fresh = checkNotNull(run.restore(saved, if (pause) 940_000 else 40_000))
        check(layer.target == null && !layer.bind(Shell(null), first))
        layer.swipeOff(previous)
        layer.release(previous)
        check(layer.activate(previous) == null && previous.translation == Offset(10, 80))
        val second = checkNotNull(layer.attach(opening, fresh))
        check(layer.bind(phone, second) && layer.attach(opening, old) == null)
        val current = checkNotNull(layer.target)
        check(current.surface == Surface.Window && current.translation == Offset(220, 0))
        check(layer.activate(current) === opening && !layer.pause(first))
        check(run.checkpoint().activeMs == 40_000L && run.checkpoint().span == saved.span)
        check(run.history().last().rate == rate)
    }
    println("P33.10 eight director switches with stale window actions rejected before and after attach")
}

private fun transferredDock() {
    val tray = listOf(IntRect(0, 480, 320, 560))
    var checks = 0
    for (rate in RealtimeRun.Rate.entries) for (paused in listOf(false, true)) for (tuck in listOf(false, true)) {
        var selected = RealtimeRun(120_000, StoryInstant(2), emptyList())
        val old = checkNotNull(selected.restore(selected.checkpoint(), 0))
        val layer = FloatingStream(IntSize(320, 560), IntSize(100, 80), IntSize(24, 24), 48) { selected.current(it) }
        val opening = Opening()
        val phone = Shell(Live(opening, "F", "L", listOf("A")))
        val first = checkNotNull(layer.attach(opening, old))
        check(layer.bind(phone, first) && old.change(30_001, rate) && old.tick(40_003))
        val window = checkNotNull(layer.target)
        layer.drag(window, Offset(0, 480))
        layer.release(window)
        if (tuck) layer.swipeOff(window) else layer.drag(window, Offset(180, 140))
        val previous = checkNotNull(layer.target)
        val at = previous.translation
        fun rejectOldInput() {
            layer.drag(previous, Offset(200, 200))
            layer.release(previous)
            layer.swipeOff(previous)
            check(layer.activate(previous) == null && previous.translation == at)
            check(!layer.pause(first) && !layer.bind(Shell(null), first))
        }
        var accept = false
        val slot = object : Handoff {
            var saved: Snapshot? = null
            override fun publish(snapshot: Snapshot): Boolean {
                check(layer.target == null)
                rejectOldInput()
                if (accept) saved = snapshot
                return accept
            }
            override fun claim() = saved.also { saved = null }
        }
        val checkpoint = selected.checkpoint()
        check(!selected.handoff(checkpoint, slot) && layer.target === previous)
        val history = selected.history()
        val saved = if (paused) checkNotNull(old.pause(40_003)) else checkpoint
        accept = true
        check(selected.handoff(saved, slot))
        selected = checkNotNull(RealtimeRun.resume(slot))
        val now = if (paused) 940_003L else 0L
        val fresh = checkNotNull(selected.restore(selected.checkpoint(), now))
        check(layer.target == null && layer.attach(opening, old) == null)
        rejectOldInput()
        val second = checkNotNull(layer.attach(opening, fresh))
        check(layer.bind(phone.copy(occupied = tray), second))
        val moved = checkNotNull(layer.target)
        rejectOldInput()
        check(layer.target === moved && moved.translation == Offset(0, 0))
        if (tuck) check(moved.surface == Surface.Tab && layer.activate(moved) == null)
        val current = checkNotNull(layer.target)
        check(current.surface == Surface.Window && layer.activate(current) === opening)
        check(selected.history() == history && selected.checkpoint().span == saved.span)
        check(fresh.tick(now + 17) && selected.checkpoint().activeMs == 40_020L)
        checks++
    }
    println("P33.10 $checks transfers including refused writes, stale inputs, tray and retained speed")
}

fun main() {
    transferredDock()
    selectedDock()
    restoredDock()
    val bounds = IntSize(320, 560)
    val window = IntSize(100, 80)
    val dock = FloatDock(bounds, window)
    val origins = listOf(Offset(0, 0), Offset(220, 0), Offset(0, 480), Offset(220, 480))
    var checks = 0
    for (mask in 0..15) {
        val occupied = origins.filterIndexed { i, _ -> mask and (1 shl i) != 0 }
            .map { IntRect(it.x, it.y, it.x + 1, it.y + 1) }
        val free = origins.filterIndexed { i, _ -> mask and (1 shl i) == 0 }
        for (x in -20..240 step 10) for (y in -20..500 step 10) {
            val px = x.coerceIn(0, 220)
            val py = y.coerceIn(0, 480)
            val expected = free.minByOrNull { kotlin.math.hypot((it.x - px).toDouble(), (it.y - py).toDouble()) }
            check(dock.settle(Offset(x, y), occupied)?.origin == expected)
            checks++
        }
    }
    val float = FloatingStream(bounds, window, IntSize(24, 24), 48)
    val opening = Opening()
    val live = Live(opening, "F", "L", listOf("A"))
    val phone = Shell(live)
    float.bind(phone)
    val first = checkNotNull(float.target)
    repeat(1000) { float.drag(first, Offset(it, it)) }
    val beats = mutableListOf("A", "B")
    val next = phone.copy(live = Live(opening, "F", "L", beats))
    beats.add("C")
    float.bind(next)
    check(first === float.target && first.translation == Offset(999, 999) && first.content.newest == "B")
    float.release(first)
    check(first.translation == origins.last())
    val tray = mutableListOf(IntRect(0, 480, 320, 560))
    float.bind(next.copy(occupied = tray))
    tray.clear()
    val moved = checkNotNull(float.target)
    check(moved !== first && moved.translation == origins[1])
    float.drag(moved, Offset(0, 480))
    float.release(moved)
    check(moved.translation == origins.first())
    check(float.activate(first) == null && float.activate(moved) === opening)
    float.swipeOff(moved)
    val tab = checkNotNull(float.target)
    check(tab.surface == Surface.Tab && float.activate(moved) == null)
    float.bind(next.copy(occupied = listOf(IntRect(0, 0, 320, 500))))
    val action = checkNotNull(float.target)
    check(action.surface == Surface.ShellAction && action.translation == null && float.activate(action) === opening)
    float.bind(next)
    check(float.target?.surface == Surface.Tab && float.activate(tab) == null)
    check(float.activate(checkNotNull(float.target)) == null && float.target?.surface == Surface.Window)
    for (hidden in listOf(phone.copy(locked = true), phone.copy(pageOpen = true), phone.copy(enabled = false),
        phone.copy(scene = Scene.Away), Shell(null))) {
        val old = checkNotNull(float.target)
        float.bind(hidden)
        check(float.target == null && float.activate(old) == null)
        float.bind(phone)
        check(float.activate(old) == null)
    }
    float.swipeOff(checkNotNull(float.target))
    float.bind(Shell(Live(Opening(), "F", "L", emptyList())))
    check(float.target?.surface == Surface.Window && float.target?.content?.newest == null)
    println("P33.10 $checks drops over 16 masks, 1000 translations, tray, tab, no space, 5 hidden states")
}
