package studio.ui.phone

import studio.ui.phone.shell.FloatDock
import studio.ui.phone.shell.FloatDock.*
import studio.ui.phone.shell.FloatingStream
import studio.ui.phone.shell.FloatingStream.*

fun main() {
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
