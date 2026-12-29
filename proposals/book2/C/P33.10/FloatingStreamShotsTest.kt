package studio.ui.phone

import studio.ui.phone.shell.FloatDock.*
import studio.ui.phone.shell.FloatingStream
import studio.ui.phone.shell.FloatingStream.*

fun main() {
    val layer = FloatingStream(IntSize(320, 560), IntSize(100, 80), IntSize(24, 24), 48)
    val opening = Opening()
    val beats = listOf("A", "B")
    val chat = Shell(Live(opening, "F", "L", beats), occupied = listOf(IntRect(0, 0, 320, 48)))
    layer.bind(chat)
    val window = checkNotNull(layer.target)
    check(window.translation == Offset(220, 480) && window.content == Miniature("F", "L", "B"))
    check(window.content.maxLines == 2)
    layer.bind(Shell(Live(opening, "F", "L", beats, sceneShowsItem = true), scene = Scene.InHand))
    val scene = checkNotNull(layer.target)
    check(scene.content == Miniature("F", "L", null) && layer.activate(window) == null)
    layer.swipeOff(scene)
    check(layer.target?.surface == Surface.Tab && layer.target?.translation == Offset(272, 512))
    println("P33.10 three synthetic layer plans only, no SHOT evidence")
}
